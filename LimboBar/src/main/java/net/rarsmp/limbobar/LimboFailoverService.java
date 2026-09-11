package net.rarsmp.limbobar;

import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.slf4j.Logger;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class LimboFailoverService {

    private static final long PING_TIMEOUT_MS = 1000L;

    private final ProxyServer proxy;
    private final Logger logger;
    private final Path configPath;

    private String limboServer = "limbo";
    private List<String> monitoredServers = List.of("rarsmp", "dev");
    private final Map<UUID, String> pendingReturn = new ConcurrentHashMap<>();
    private final Set<String> unavailableServers = ConcurrentHashMap.newKeySet();

    LimboFailoverService(ProxyServer proxy, Logger logger, Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.configPath = dataDirectory.resolve("config.yml");
    }

    void reload() {
        try {
            Files.createDirectories(configPath.getParent());
            if (!Files.exists(configPath)) {
                try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
                    if (in != null) {
                        Files.copy(in, configPath);
                    }
                }
            }
            Object loaded;
            try (InputStream in = Files.newInputStream(configPath)) {
                loaded = new Yaml().load(in);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> config = loaded instanceof Map<?, ?> map
                    ? (Map<String, Object>) map
                    : Map.of();

            limboServer = str(config, "limbo-server", "limbo").toLowerCase(Locale.ROOT);
            monitoredServers = list(config, "monitored-servers").stream()
                    .map(Object::toString)
                    .map(value -> value.toLowerCase(Locale.ROOT))
                    .filter(value -> !value.isBlank())
                    .toList();
            if (monitoredServers.isEmpty()) {
                monitoredServers = List.of("rarsmp", "dev");
            }
        } catch (IOException ex) {
            logger.warn("[LimboBar] Failed to load config, using defaults", ex);
        }
    }

    void handlePreConnect(ServerPreConnectEvent event) {
        Player player = event.getPlayer();
        RegisteredServer target = event.getOriginalServer();
        if (target == null) {
            return;
        }

        String targetName = target.getServerInfo().getName().toLowerCase(Locale.ROOT);
        Optional<String> pendingOrigin = pendingOrigin(player.getUniqueId());

        if (pendingOrigin.isPresent()) {
            String origin = pendingOrigin.get();
            if (isMonitored(origin)) {
                if (isServerReachable(origin)) {
                    redirect(event, origin);
                    pendingReturn.remove(player.getUniqueId());
                    return;
                }
                if (!targetName.equals(limboServer)) {
                    redirect(event, limboServer);
                }
                return;
            }
        }

        if (isMonitored(targetName) && !isServerReachable(targetName)) {
            rememberPending(player.getUniqueId(), targetName);
            redirect(event, limboServer);
        }
    }

    void handleKickedFromServer(KickedFromServerEvent event) {
        String from = event.getServer().getServerInfo().getName().toLowerCase(Locale.ROOT);

        if (from.equals(limboServer)) {
            if (event.kickedDuringServerConnect()) {
                pendingOrigin(event.getPlayer().getUniqueId()).ifPresent(origin ->
                        rememberPending(event.getPlayer().getUniqueId(), origin));
            }
            return;
        }

        if (!isMonitored(from)) {
            return;
        }
        if (!shouldFailoverToLimbo(event)) {
            return;
        }

        Optional<RegisteredServer> limbo = proxy.getServer(limboServer);
        if (limbo.isEmpty()) {
            logger.warn("[LimboBar] Limbo server '{}' is not registered on the proxy", limboServer);
            return;
        }

        rememberPending(event.getPlayer().getUniqueId(), from);
        unavailableServers.add(from);
        event.setResult(KickedFromServerEvent.RedirectPlayer.create(limbo.get()));
        // Silent: no console line when a player is moved to limbo.
    }

    void handleServerConnected(Player player, String newServer, Optional<RegisteredServer> previous) {
        if (newServer.equalsIgnoreCase(limboServer)) {
            previous.ifPresent(prev -> {
                String previousName = prev.getServerInfo().getName().toLowerCase(Locale.ROOT);
                if (isMonitored(previousName)) {
                    rememberPending(player.getUniqueId(), previousName);
                }
            });
            return;
        }

        if (isMonitored(newServer)) {
            pendingReturn.remove(player.getUniqueId());
            unavailableServers.remove(newServer.toLowerCase(Locale.ROOT));
        }
    }

    void handleDisconnect(Player player) {
        player.getCurrentServer().ifPresent(connection -> {
            String current = connection.getServerInfo().getName().toLowerCase(Locale.ROOT);
            if (isMonitored(current)) {
                rememberPending(player.getUniqueId(), current);
            }
        });
    }

    void pollReturns() {
        Optional<RegisteredServer> limbo = proxy.getServer(limboServer);
        if (limbo.isEmpty()) {
            return;
        }

        for (Player player : limbo.get().getPlayersConnected()) {
            pendingOrigin(player.getUniqueId()).ifPresent(origin -> {
                if (!isMonitored(origin) || !isServerReachable(origin)) {
                    return;
                }
                proxy.getServer(origin).ifPresent(target ->
                        player.createConnectionRequest(target).connect().thenAccept(result -> {
                            if (result.isSuccessful()) {
                                pendingReturn.remove(player.getUniqueId());
                                unavailableServers.remove(origin);
                                // Silent: no console line when a player is returned from limbo.
                            }
                        }));
            });
        }

        unavailableServers.removeIf(this::isServerReachable);
    }

    private boolean shouldFailoverToLimbo(KickedFromServerEvent event) {
        Component reason = event.getServerKickReason().orElse(Component.empty());
        String plain = PlainTextComponentSerializer.plainText().serialize(reason).toLowerCase(Locale.ROOT);

        // Intentional rejections are NEVER sent to limbo — the player just sees the kick message.
        // Whitelist is the key case: it happens "during connect" but the server is fully online,
        // so we must not shuffle the player to limbo (and then bounce them back forever).
        if (containsAny(plain,
                "whitelist",
                "white-list",
                "not whitelisted",
                "unauthorized",
                "unfair advantage",
                "rarsmp.com",
                "cheating",
                "banned",
                "appeal",
                "invalid session",
                "you cannot join",
                "no permission",
                "not permitted",
                "kicked by an operator")) {
            return false;
        }

        // Clear "server is down / restarting" messages -> limbo.
        if (plain.isBlank() || containsAny(plain,
                "unable to connect",
                "unable to join",
                "could not connect",
                "connection refused",
                "connection lost",
                "lost connection",
                "timed out",
                "read timed out",
                "end of stream",
                "internal exception",
                "internal connection",
                "internal error",
                "internal server error",
                "server is restarting",
                "server is closed",
                "disconnected",
                "shutting down",
                "restarting")) {
            return true;
        }

        // Unknown reason: only failover when the backend is genuinely offline/unreachable.
        // A reachable server that kicked the player for some other reason stays a normal kick,
        // so whitelist/permission plugins with custom messages are handled correctly too.
        return !isServerReachable(event.getServer().getServerInfo().getName());
    }

    private void redirect(ServerPreConnectEvent event, String serverName) {
        proxy.getServer(serverName).ifPresent(server ->
                event.setResult(ServerPreConnectEvent.ServerResult.allowed(server)));
    }

    private void rememberPending(UUID uuid, String origin) {
        pendingReturn.put(uuid, origin.toLowerCase(Locale.ROOT));
    }

    private Optional<String> pendingOrigin(UUID uuid) {
        return Optional.ofNullable(pendingReturn.get(uuid));
    }

    private boolean isMonitored(String serverName) {
        return monitoredServers.contains(serverName.toLowerCase(Locale.ROOT));
    }

    private boolean isServerReachable(String serverName) {
        String normalized = serverName.toLowerCase(Locale.ROOT);
        if (!unavailableServers.contains(normalized)) {
            Optional<RegisteredServer> server = proxy.getServer(normalized);
            if (server.isEmpty()) {
                return false;
            }
            try {
                server.get().ping().orTimeout(PING_TIMEOUT_MS, TimeUnit.MILLISECONDS).join();
                return true;
            } catch (Exception ignored) {
                unavailableServers.add(normalized);
            }
        }
        Optional<RegisteredServer> server = proxy.getServer(normalized);
        if (server.isEmpty()) {
            return false;
        }
        try {
            server.get().ping().orTimeout(PING_TIMEOUT_MS, TimeUnit.MILLISECONDS).join();
            unavailableServers.remove(normalized);
            return true;
        } catch (Exception ignored) {
            unavailableServers.add(normalized);
            return false;
        }
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Map<String, Object> config, String key) {
        Object value = config.get(key);
        if (value instanceof List<?> list) {
            return (List<Object>) list;
        }
        return List.of();
    }

    private static String str(Map<String, Object> config, String key, String fallback) {
        Object value = config.get(key);
        return value == null ? fallback : value.toString();
    }
}
