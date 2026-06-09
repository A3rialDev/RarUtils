package net.rarsmp.rarutils.social;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.AsyncExecutor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class PlayerPresenceService {

    private final RarUtils plugin;
    private final PlayerPresenceRepository repository;
    private int heartbeatTaskId = -1;

    public PlayerPresenceService(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.repository = new PlayerPresenceRepository(plugin, asyncExecutor);
    }

    public void start() throws Exception {
        repository.connect();
        heartbeatTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::heartbeatOnlinePlayers, 20L * 30L, 20L * 30L);
    }

    public void shutdown() {
        if (heartbeatTaskId != -1) {
            Bukkit.getScheduler().cancelTask(heartbeatTaskId);
            heartbeatTaskId = -1;
        }
        repository.close();
    }

    public PlayerPresenceRepository getRepository() {
        return repository;
    }

    public String currentServerName() {
        return currentServerId();
    }

    public String resolveCurrentServerLabel() {
        return resolveDisplayName(currentServerId());
    }

    private String currentServerId() {
        var crossServer = plugin.getCrossServerService();
        if (crossServer != null) {
            String crossName = crossServer.currentServerName();
            if (crossName != null && !crossName.isBlank()) {
                return crossName.trim();
            }
        }
        String configured = plugin.getDatabaseService().getServerName();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        return plugin.getServer().getName();
    }

    public String formatServerLabel(String serverId) {
        String display = resolveDisplayName(serverId);
        String prefix = plugin.getSocialConfig().getString("settings.server-prefix", "&#55aaff&lSERVER &#FFFFFF");
        if (display == null || display.isBlank() || display.equalsIgnoreCase(serverId)) {
            return prefix + serverId;
        }
        return prefix + display;
    }

    public String resolveDisplayName(String serverId) {
        if (serverId == null || serverId.isBlank()) {
            return serverId;
        }
        ConfigurationSection servers = plugin.getDatabaseService().getConfig()
                .getConfigurationSection("cross-server.servers");
        if (servers != null) {
            ConfigurationSection section = servers.getConfigurationSection(serverId);
            if (section != null) {
                String display = section.getString("display-name");
                if (display != null && !display.isBlank()) {
                    return display;
                }
            }
        }
        ConfigurationSection rtp = plugin.getDatabaseService().getRtpRegions();
        if (rtp != null) {
            for (String key : rtp.getKeys(false)) {
                ConfigurationSection section = rtp.getConfigurationSection(key);
                if (section != null && serverId.equalsIgnoreCase(section.getString("target"))) {
                    String display = section.getString("display-name");
                    if (display != null && !display.isBlank()) {
                        return display;
                    }
                }
            }
        }
        ConfigurationSection spawn = plugin.getDatabaseService().getSpawnServers();
        if (spawn != null) {
            for (String key : spawn.getKeys(false)) {
                ConfigurationSection section = spawn.getConfigurationSection(key);
                if (section != null && serverId.equalsIgnoreCase(section.getString("target"))) {
                    String display = section.getString("display-name");
                    if (display != null && !display.isBlank()) {
                        return display;
                    }
                }
            }
        }
        return serverId;
    }

    public void trackJoin(Player player) {
        repository.upsert(player.getUniqueId(), player.getName(), currentServerName());
    }

    public void trackQuit(Player player) {
        repository.upsert(player.getUniqueId(), player.getName(), currentServerName());
    }

    public CompletableFuture<Optional<PlayerPresenceRepository.PresenceRecord>> findPlayer(String input) {
        Optional<PlayerPresenceRepository.PresenceRecord> local = repository.findLocalOnline(input, currentServerName());
        if (local.isPresent()) {
            return CompletableFuture.completedFuture(local);
        }
        return repository.findByName(input).thenApply(result -> {
            if (result.isPresent()) {
                return result;
            }
            OfflinePlayer offline = repository.resolveOffline(input);
            if (offline == null) {
                return Optional.<PlayerPresenceRepository.PresenceRecord>empty();
            }
            Optional<PlayerPresenceRepository.PresenceRecord> byUuid = repository.findByUuid(offline.getUniqueId()).join();
            if (byUuid.isPresent()) {
                return byUuid;
            }
            String name = offline.getName() != null ? offline.getName() : input;
            return Optional.of(new PlayerPresenceRepository.PresenceRecord(
                    offline.getUniqueId(), name, currentServerName(), 0L));
        });
    }

    public List<String> tabCompleteNames(String prefix) {
        String needle = prefix.toLowerCase(Locale.ROOT);
        List<String> names = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                names.add(online.getName());
            }
        }
        return names;
    }

    private void heartbeatOnlinePlayers() {
        String server = currentServerName();
        for (Player player : Bukkit.getOnlinePlayers()) {
            repository.upsert(player.getUniqueId(), player.getName(), server);
        }
    }
}
