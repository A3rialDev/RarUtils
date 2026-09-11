package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Detects relog-scout behaviour: quick rejoins and players who spawn near someone then leave instantly.
 */
public final class RelogDetectionListener implements Listener {

    private record JoinSession(long joinedAtMs, Location joinLocation, boolean nearPlayer) {}

    private final RarUtils plugin;
    private final Map<UUID, Long> lastQuitMs = new ConcurrentHashMap<>();
    private final Map<UUID, JoinSession> activeSessions = new ConcurrentHashMap<>();

    public RelogDetectionListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getSusConfig().getBoolean("relog.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();

        int quickRejoinSeconds = Math.max(1, plugin.getSusConfig().getInt("relog.quick-rejoin-seconds", 15));
        if (requiresRecentRtp(player, quickRejoinSeconds * 1000L)) {
            return;
        }
        Long lastQuit = lastQuitMs.get(id);
        if (lastQuit != null) {
            long sinceQuitMs = now - lastQuit;
            if (sinceQuitMs <= quickRejoinSeconds * 1000L) {
                flag(player, "Quick relog (" + formatSeconds(sinceQuitMs) + " since quit)");
            }
        }

        int proximity = Math.max(4, plugin.getSusConfig().getInt("relog.scout-proximity-blocks", 48));
        boolean nearPlayer = isNearAnotherPlayer(player.getLocation(), player, proximity);
        activeSessions.put(id, new JoinSession(now, player.getLocation().clone(), nearPlayer));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getSusConfig().getBoolean("relog.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        lastQuitMs.put(id, now);

        JoinSession session = activeSessions.remove(id);
        if (session == null) {
            return;
        }

        int maxSessionSeconds = Math.max(1, plugin.getSusConfig().getInt("relog.scout-max-session-seconds", 8));
        long sessionMs = now - session.joinedAtMs();
        if (sessionMs <= maxSessionSeconds * 1000L && session.nearPlayer()) {
            flag(player, "Relog scout (left " + formatSeconds(sessionMs) + " after spawning near player)");
        }
    }

    private boolean isNearAnotherPlayer(Location location, Player self, int blocks) {
        if (location.getWorld() == null) {
            return false;
        }
        double maxDistSq = (double) blocks * blocks;
        for (Player other : location.getWorld().getPlayers()) {
            if (other.equals(self) || !other.isOnline()) {
                continue;
            }
            if (other.getLocation().distanceSquared(location) <= maxDistSq) {
                return true;
            }
        }
        return false;
    }

    private void flag(Player player, String reason) {
        SuspicionService service = plugin.getSuspicionService();
        if (service != null) {
            service.flag(player, reason);
        }
    }

    private boolean requiresRecentRtp(Player player, long windowMs) {
        if (!plugin.getSusConfig().getBoolean("relog.require-recent-rtp", true)) {
            return false;
        }
        if (plugin.getRtpSusTracker() == null) {
            return true;
        }
        return !plugin.getRtpSusTracker().hasRecentRtp(player.getUniqueId(), windowMs);
    }

    private static String formatSeconds(long ms) {
        long seconds = Math.max(1L, ms / 1000L);
        return seconds + "s";
    }
}
