package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Flags players who RTP then leave and rejoin within a short window (x-ray scout behaviour). */
public final class RtpSusTracker {

    private final RarUtils plugin;
    private final Map<UUID, Long> lastRtpCompletedMs = new ConcurrentHashMap<>();
    private final Map<UUID, Long> quitAfterRtpMs = new ConcurrentHashMap<>();

    public RtpSusTracker(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void recordRtp(Player player) {
        if (player == null || !isEnabled()) {
            return;
        }
        UUID id = player.getUniqueId();
        lastRtpCompletedMs.put(id, System.currentTimeMillis());
        quitAfterRtpMs.remove(id);
    }

    public void onQuit(Player player) {
        if (player == null || !isEnabled()) {
            return;
        }
        UUID id = player.getUniqueId();
        Long rtpAt = lastRtpCompletedMs.get(id);
        if (rtpAt == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - rtpAt <= windowMs()) {
            quitAfterRtpMs.put(id, now);
        }
    }

    public void onJoin(Player player) {
        if (player == null || !isEnabled()) {
            return;
        }
        UUID id = player.getUniqueId();
        Long rtpAt = lastRtpCompletedMs.get(id);
        Long quitAt = quitAfterRtpMs.remove(id);
        if (rtpAt == null || quitAt == null) {
            cleanupExpired(id);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - rtpAt <= windowMs()) {
            long seconds = Math.max(1L, (now - rtpAt) / 1000L);
            SuspicionService service = plugin.getSuspicionService();
            if (service != null) {
                service.flag(player, "RTP leave/rejoin (" + seconds + "s after RTP)");
            }
            lastRtpCompletedMs.remove(id);
            return;
        }
        cleanupExpired(id);
    }

    public void clear(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        lastRtpCompletedMs.remove(id);
        quitAfterRtpMs.remove(id);
    }

    public boolean hasRecentRtp(UUID id, long withinMs) {
        if (id == null) {
            return false;
        }
        Long rtpAt = lastRtpCompletedMs.get(id);
        return rtpAt != null && (System.currentTimeMillis() - rtpAt) <= Math.max(1000L, withinMs);
    }

    private void cleanupExpired(UUID id) {
        Long rtpAt = lastRtpCompletedMs.get(id);
        if (rtpAt == null) {
            return;
        }
        if (System.currentTimeMillis() - rtpAt > windowMs()) {
            lastRtpCompletedMs.remove(id);
            quitAfterRtpMs.remove(id);
        }
    }

    private boolean isEnabled() {
        return plugin.getSusConfig().getBoolean("rtp.enabled", true);
    }

    private long windowMs() {
        int seconds = Math.max(1, plugin.getSusConfig().getInt("rtp.leave-rejoin-seconds", 30));
        return seconds * 1000L;
    }
}
