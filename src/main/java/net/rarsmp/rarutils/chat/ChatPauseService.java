package net.rarsmp.rarutils.chat;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporarily hides incoming public chat for a player so command / system messages stay readable.
 */
public final class ChatPauseService {

    private final RarUtils plugin;
    private final Map<UUID, Long> pausedUntil = new ConcurrentHashMap<>();

    public ChatPauseService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        pausedUntil.clear();
    }

    public boolean enabled() {
        FileConfiguration config = plugin.getChatConfig();
        return config != null && config.getBoolean("pause.enabled", true);
    }

    public boolean pauseOnCommand() {
        FileConfiguration config = plugin.getChatConfig();
        return config != null && config.getBoolean("pause.on-command", true);
    }

    public long pauseDurationMs() {
        FileConfiguration config = plugin.getChatConfig();
        if (config == null) {
            return 4000L;
        }
        return Math.max(500L, config.getLong("pause.duration-seconds", 4) * 1000L);
    }

    public boolean isPaused(Player player) {
        if (player == null || !enabled()) {
            return false;
        }
        Long until = pausedUntil.get(player.getUniqueId());
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() >= until) {
            pausedUntil.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    public void pause(Player player) {
        pause(player, pauseDurationMs());
    }

    public void pause(Player player, long durationMs) {
        if (player == null || !enabled() || durationMs <= 0L) {
            return;
        }
        pausedUntil.put(player.getUniqueId(), System.currentTimeMillis() + durationMs);
    }

    public void clear(UUID playerId) {
        if (playerId != null) {
            pausedUntil.remove(playerId);
        }
    }
}
