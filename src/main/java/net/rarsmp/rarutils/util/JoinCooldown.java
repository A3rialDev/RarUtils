package net.rarsmp.rarutils.util;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Simple per-player cooldown for queue join spam. */
public final class JoinCooldown {

    private final Map<UUID, Long> lastAttemptMs = new ConcurrentHashMap<>();
    private final long cooldownMs;

    public JoinCooldown(long cooldownSeconds) {
        this.cooldownMs = Math.max(0L, cooldownSeconds) * 1000L;
    }

    public boolean tryAcquire(Player player) {
        if (player == null || cooldownMs <= 0L) {
            return true;
        }
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long previous = lastAttemptMs.get(uuid);
        if (previous != null && now - previous < cooldownMs) {
            return false;
        }
        lastAttemptMs.put(uuid, now);
        return true;
    }

    public long remainingSeconds(Player player) {
        if (player == null || cooldownMs <= 0L) {
            return 0L;
        }
        Long previous = lastAttemptMs.get(player.getUniqueId());
        if (previous == null) {
            return 0L;
        }
        long remaining = cooldownMs - (System.currentTimeMillis() - previous);
        return remaining <= 0L ? 0L : (remaining + 999L) / 1000L;
    }

    public void clear(UUID uuid) {
        lastAttemptMs.remove(uuid);
    }
}
