package net.rarsmp.rargate.gate;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.rarsmp.rargate.RarGate;
import net.rarsmp.rargate.util.TextUtil;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Mirrors active BANs from the main server's RarUtils punishment store (MySQL yaml blob,
 * namespace "punishments") onto configured proxy servers — a ban on the main server also
 * blocks the event server, while the lobby stays reachable.
 */
public final class NetworkBanSyncService {

    public record NetworkBan(String reason, long expiresAt) {
        boolean expired() {
            return expiresAt > 0L && expiresAt <= System.currentTimeMillis();
        }
    }

    private final RarGate plugin;
    private final Path configPath;

    private volatile Map<UUID, NetworkBan> bans = Map.of();
    private ScheduledTask pollTask;

    private boolean enabled;
    private List<String> syncedServers = List.of();
    private long pollSeconds = 30L;
    private String jdbcUrl = "";
    private String dbUser = "";
    private String dbPassword = "";
    private Map<String, Object> screenSection = Map.of();

    public NetworkBanSyncService(RarGate plugin, Path dataDirectory) {
        this.plugin = plugin;
        this.configPath = dataDirectory.resolve("config.yml");
    }

    @SuppressWarnings("unchecked")
    public void reload() {
        Map<String, Object> root = Map.of();
        try (InputStream in = Files.newInputStream(configPath)) {
            Object loaded = new Yaml().load(in);
            root = loaded instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        } catch (IOException e) {
            plugin.getLogger().error("[BanSync] Failed to load RarGate config", e);
        }
        Map<String, Object> section = map(root, "ban-sync");
        enabled = section.get("enabled") instanceof Boolean b ? b : false;
        Object serversRaw = section.get("servers");
        List<String> servers = new ArrayList<>();
        if (serversRaw instanceof List<?> list) {
            for (Object value : list) {
                if (value != null && !value.toString().isBlank()) {
                    servers.add(value.toString().toLowerCase(Locale.ROOT));
                }
            }
        }
        syncedServers = List.copyOf(servers);
        pollSeconds = Math.max(5L, section.get("poll-seconds") instanceof Number n ? n.longValue() : 30L);
        Map<String, Object> mysql = map(section, "mysql");
        jdbcUrl = "jdbc:mysql://" + str(mysql, "host", "127.0.0.1") + ":" + str(mysql, "port", "3306")
                + "/" + str(mysql, "database", "")
                + "?useSSL=false&connectTimeout=5000&socketTimeout=10000";
        dbUser = str(mysql, "username", "");
        dbPassword = str(mysql, "password", "");
        screenSection = map(section, "screen");

        if (pollTask != null) {
            pollTask.cancel();
            pollTask = null;
        }
        if (!enabled || syncedServers.isEmpty()) {
            bans = Map.of();
            return;
        }
        pollTask = plugin.getServer().getScheduler()
                .buildTask(plugin, this::refresh)
                .delay(Duration.ofSeconds(2))
                .repeat(Duration.ofSeconds(pollSeconds))
                .schedule();
        plugin.getLogger().info("[BanSync] Mirroring main-server bans onto {} every {}s",
                syncedServers, pollSeconds);
    }

    public void shutdown() {
        if (pollTask != null) {
            pollTask.cancel();
            pollTask = null;
        }
    }

    public boolean isSyncedServer(String serverName) {
        return enabled && serverName != null && syncedServers.contains(serverName.toLowerCase(Locale.ROOT));
    }

    public Optional<NetworkBan> activeBan(UUID uuid) {
        NetworkBan ban = bans.get(uuid);
        return ban == null || ban.expired() ? Optional.empty() : Optional.of(ban);
    }

    public Component buildScreen(NetworkBan ban) {
        String duration = ban.expiresAt() < 0L ? "Never (permanent)"
                : GateDurationUtil.formatDuration(Math.max(0L, ban.expiresAt() - System.currentTimeMillis()));
        Component result = Component.empty();
        String title = str(screenSection, "title", "&#FF8C42&lrarsmp.com");
        result = result.append(TextUtil.parse(title)).append(Component.newline());
        Object linesRaw = screenSection.get("lines");
        List<?> lines = linesRaw instanceof List<?> list ? list : List.of();
        for (Object lineObj : lines) {
            if (lineObj == null) {
                continue;
            }
            String line = lineObj.toString()
                    .replace("{reason}", ban.reason())
                    .replace("{duration}", duration);
            result = result.append(TextUtil.parse(line)).append(Component.newline());
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private void refresh() {
        if (!enabled) {
            return;
        }
        String content;
        // Direct driver instantiation — DriverManager can't see drivers shaded into a
        // Velocity plugin's classloader.
        java.util.Properties props = new java.util.Properties();
        props.setProperty("user", dbUser);
        props.setProperty("password", dbPassword);
        try (Connection connection = new com.mysql.cj.jdbc.Driver().connect(jdbcUrl, props);
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT content FROM rarutils_yaml_data WHERE namespace = 'punishments'")) {
            try (ResultSet result = statement.executeQuery()) {
                content = result.next() ? result.getString("content") : null;
            }
        } catch (Exception e) {
            plugin.getLogger().warn("[BanSync] Failed to read punishments from MySQL: {}", e.getMessage());
            return;
        }
        if (content == null || content.isBlank()) {
            bans = Map.of();
            return;
        }

        Map<UUID, NetworkBan> next = new HashMap<>();
        try {
            Object loaded = new Yaml().load(content);
            Map<String, Object> root = loaded instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
            Map<String, Object> punishments = map(root, "punishments");
            long now = System.currentTimeMillis();
            for (Object entryRaw : punishments.values()) {
                if (!(entryRaw instanceof Map<?, ?> entry)) {
                    continue;
                }
                if (!"BAN".equalsIgnoreCase(str(entry, "type", ""))
                        || !(entry.get("active") instanceof Boolean active && active)) {
                    continue;
                }
                long expiresAt = entry.get("expires-at") instanceof Number n ? n.longValue() : -1L;
                if (expiresAt > 0L && expiresAt <= now) {
                    continue;
                }
                try {
                    UUID uuid = UUID.fromString(str(entry, "uuid", ""));
                    next.put(uuid, new NetworkBan(str(entry, "reason", "No reason"), expiresAt));
                } catch (IllegalArgumentException ignored) {
                    // skip malformed uuid entries
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warn("[BanSync] Failed to parse punishments yaml: {}", e.getMessage());
            return;
        }
        bans = Map.copyOf(next);
        kickBannedFromSyncedServers();
    }

    /** A ban issued while the player is already on a synced server takes effect immediately. */
    private void kickBannedFromSyncedServers() {
        for (RegisteredServer server : plugin.getServer().getAllServers()) {
            if (!isSyncedServer(server.getServerInfo().getName())) {
                continue;
            }
            for (Player player : server.getPlayersConnected()) {
                activeBan(player.getUniqueId()).ifPresent(ban -> {
                    plugin.getLogger().info("[BanSync] Kicking {} from {} — banned on main ({})",
                            player.getUsername(), server.getServerInfo().getName(), ban.reason());
                    player.disconnect(buildScreen(ban));
                });
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Map<String, Object> root, String key) {
        Object value = root.get(key);
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private static String str(Map<?, ?> map, String key, String fallback) {
        Object value = map.get(key);
        return value == null ? fallback : value.toString();
    }
}
