package net.rarsmp.rarutils.listener;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hides vanilla join/quit chat and optionally broadcasts returning-player join lines.
 * First-time welcome messages are handled separately by {@link net.rarsmp.rarutils.stats.PlayerStatsService}.
 */
public final class JoinMessageListener implements Listener {

    private final RarUtils plugin;
    /** Last join-broadcast time per player — prevents reconnect spam. */
    private final Map<UUID, Long> lastJoinBroadcastMs = new ConcurrentHashMap<>();

    public JoinMessageListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoinHideVanilla(PlayerJoinEvent event) {
        event.joinMessage(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinBroadcast(PlayerJoinEvent event) {
        FileConfiguration config = plugin.getMessagesConfig();
        announceLobbySwitchJoin(event.getPlayer(), config);
        if (config == null || !config.getBoolean("join-broadcast.enabled", true)) {
            return;
        }
        Player joined = event.getPlayer();

        long rateLimitMs = Math.max(0L, config.getLong("join-broadcast.rate-limit-seconds", 45L)) * 1000L;
        if (rateLimitMs > 0L) {
            UUID uuid = joined.getUniqueId();
            long now = System.currentTimeMillis();
            Long previous = lastJoinBroadcastMs.get(uuid);
            if (previous != null && now - previous < rateLimitMs) {
                return;
            }
            lastJoinBroadcastMs.put(uuid, now);
        }

        String body = config.getString("join-broadcast.message", "&a&l+ &7{player}")
                .replace("{player}", joined.getName());
        broadcastJoinQuitMessage(joined, TextUtil.parse(body));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuitHideVanilla(PlayerQuitEvent event) {
        event.quitMessage(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player leaving = event.getPlayer();
        announceLobbySwitchLeave(leaving, plugin.getMessagesConfig());
        broadcastQuitMessage(leaving);
        if (plugin.getRandomCoordsService() != null) {
            plugin.getRandomCoordsService().clear(leaving.getUniqueId());
        }
    }

    private void broadcastQuitMessage(Player leaving) {
        FileConfiguration config = plugin.getMessagesConfig();
        if (config == null || !config.getBoolean("quit-broadcast.enabled", true)) {
            return;
        }
        String body = config.getString("quit-broadcast.message", "&#FF5555&l- &7{player}")
                .replace("{player}", leaving.getName());
        broadcastJoinQuitMessage(leaving, TextUtil.parse(body));
    }

    private void announceLobbySwitchJoin(Player joined, FileConfiguration config) {
        if (config == null || !config.getBoolean("lobby-switch-broadcast.enabled", true)) {
            return;
        }
        if (!isLobbyServer()) {
            return;
        }
        var sessions = plugin.getCrossServerSessionService();
        if (sessions == null) {
            return;
        }
        Optional<String> previousOpt = sessions.findActiveSession(joined.getUniqueId());
        if (previousOpt.isEmpty()) {
            return;
        }
        String previous = previousOpt.get();
        if (previous.equalsIgnoreCase(currentServerName()) || previous.equalsIgnoreCase("lobby")) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(config.getString(
                "lobby-switch-broadcast.prefix", "&#2ba9fb&lRARUTILS &#888888▶"));
        String body = config.getString(
                        "lobby-switch-broadcast.join-message",
                        "{prefix} &#55FFAA{player} &#FFFFFFjoined lobby from &#55AAFF{server}")
                .replace("{prefix}", prefix)
                .replace("{player}", joined.getName())
                .replace("{server}", previous);
        broadcastLobbyMessage(joined, TextUtil.parse(body));
    }

    private void announceLobbySwitchLeave(Player leaving, FileConfiguration config) {
        if (config == null || !config.getBoolean("lobby-switch-broadcast.enabled", true)) {
            return;
        }
        if (!isLobbyServer()) {
            return;
        }
        var sessions = plugin.getCrossServerSessionService();
        if (sessions == null) {
            return;
        }
        Optional<String> targetOpt = sessions.findMovingTarget(leaving.getUniqueId());
        if (targetOpt.isEmpty()) {
            return;
        }
        String target = targetOpt.get();
        if (target.equalsIgnoreCase(currentServerName()) || target.equalsIgnoreCase("lobby")) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(config.getString(
                "lobby-switch-broadcast.prefix", "&#2ba9fb&lRARUTILS &#888888▶"));
        String body = config.getString(
                        "lobby-switch-broadcast.leave-message",
                        "{prefix} &#FFAA55{player} &#FFFFFFleft lobby to &#FFAA00{server}")
                .replace("{prefix}", prefix)
                .replace("{player}", leaving.getName())
                .replace("{server}", target);
        broadcastLobbyMessage(leaving, TextUtil.parse(body));
    }

    private void broadcastLobbyMessage(Player actor, Component message) {
        broadcastJoinQuitMessage(actor, message);
    }

    private void broadcastJoinQuitMessage(Player actor, Component message) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(actor)) {
                continue;
            }
            if (plugin.getPlayerSettingsService() != null
                    && !plugin.getPlayerSettingsService().getBooleanOrDefault(viewer, "join-messages", true)) {
                continue;
            }
            viewer.sendMessage(message);
        }
    }

    private boolean isLobbyServer() {
        String current = currentServerName();
        return current != null && current.equalsIgnoreCase("lobby");
    }

    private String currentServerName() {
        if (plugin.getCrossServerService() != null) {
            String current = plugin.getCrossServerService().currentServerName();
            if (current != null && !current.isBlank()) {
                return current;
            }
        }
        return plugin.getDatabaseService().getServerName();
    }
}
