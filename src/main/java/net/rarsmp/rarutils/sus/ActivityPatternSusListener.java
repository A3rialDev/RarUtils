package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Flags repetitive mining or spawner activity in the same area for an extended period (macro / bot patterns).
 */
public final class ActivityPatternSusListener implements Listener {

    private static final class ZoneSession {
        private final String zoneKey;
        private final long startedAtMs;
        private volatile long lastActivityMs;
        private volatile int actionCount;
        private volatile boolean flagged;

        ZoneSession(String zoneKey, long now) {
            this.zoneKey = zoneKey;
            this.startedAtMs = now;
            this.lastActivityMs = now;
            this.actionCount = 1;
        }

        void touch(long now) {
            lastActivityMs = now;
            actionCount++;
        }

        long durationMs(long now) {
            return now - startedAtMs;
        }
    }

    private final RarUtils plugin;
    private final Map<UUID, ZoneSession> miningSessions = new ConcurrentHashMap<>();
    private final Map<UUID, ZoneSession> spawnerSessions = new ConcurrentHashMap<>();
    private BukkitTask checkTask;

    public ActivityPatternSusListener(RarUtils plugin) {
        this.plugin = plugin;
        if (plugin.getSusConfig().getBoolean("activity.enabled", true)) {
            long intervalTicks = Math.max(20L, plugin.getSusConfig().getLong("activity.check-interval-seconds", 60L) * 20L);
            checkTask = Bukkit.getScheduler().runTaskTimer(plugin, this::evaluateSessions, intervalTicks, intervalTicks);
        }
    }

    public void shutdown() {
        if (checkTask != null) {
            checkTask.cancel();
            checkTask = null;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!miningEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (shouldIgnore(player)) {
            return;
        }
        recordMining(player, event.getBlock().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawnerInteract(PlayerInteractEvent event) {
        if (!spawnerEnabled()) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null || clicked.getType() != Material.SPAWNER) {
            return;
        }
        Player player = event.getPlayer();
        if (shouldIgnore(player)) {
            return;
        }
        recordSpawner(player, clicked.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        miningSessions.remove(id);
        spawnerSessions.remove(id);
    }

    private void recordMining(Player player, Location location) {
        recordActivity(player, location, miningSessions, "mining");
    }

    private void recordSpawner(Player player, Location location) {
        recordActivity(player, location, spawnerSessions, "spawner");
    }

    private void recordActivity(Player player, Location location, Map<UUID, ZoneSession> sessions, String type) {
        if (location.getWorld() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        UUID id = player.getUniqueId();
        String zoneKey = zoneKey(location);
        long inactivityResetMs = inactivityResetMs();

        sessions.compute(id, (uuid, session) -> {
            if (session != null && session.flagged) {
                return session;
            }
            if (session != null
                    && session.zoneKey.equals(zoneKey)
                    && now - session.lastActivityMs <= inactivityResetMs) {
                session.touch(now);
                return session;
            }
            return new ZoneSession(zoneKey, now);
        });

        ZoneSession current = sessions.get(id);
        if (current != null && !current.flagged && meetsThreshold(current, type, now)) {
            flagActivity(player, type, current, now);
            current.flagged = true;
        }
    }

    private void evaluateSessions() {
        if (!plugin.getSusConfig().getBoolean("activity.enabled", true)) {
            return;
        }
        long now = System.currentTimeMillis();
        long inactivityResetMs = inactivityResetMs();
        evaluateMap(miningSessions, "mining", now, inactivityResetMs);
        evaluateMap(spawnerSessions, "spawner", now, inactivityResetMs);
    }

    private void evaluateMap(Map<UUID, ZoneSession> sessions, String type, long now, long inactivityResetMs) {
        for (Map.Entry<UUID, ZoneSession> entry : sessions.entrySet()) {
            ZoneSession session = entry.getValue();
            if (session == null) {
                continue;
            }
            if (now - session.lastActivityMs > inactivityResetMs) {
                sessions.remove(entry.getKey());
                continue;
            }
            if (session.flagged) {
                continue;
            }
            if (!meetsThreshold(session, type, now)) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                continue;
            }
            flagActivity(player, type, session, now);
            session.flagged = true;
        }
    }

    private boolean meetsThreshold(ZoneSession session, String type, long now) {
        long minDurationMs = minDurationMinutes() * 60_000L;
        if (session.durationMs(now) < minDurationMs) {
            return false;
        }
        int minActions = type.equals("mining") ? minMiningBreaks() : minSpawnerActions();
        return session.actionCount >= minActions;
    }

    private void flagActivity(Player player, String type, ZoneSession session, long now) {
        SuspicionService service = plugin.getSuspicionService();
        if (service == null) {
            return;
        }
        long minutes = Math.max(1L, session.durationMs(now) / 60_000L);
        if ("mining".equals(type)) {
            service.flag(player, "Repetitive mining (" + minutes + "m in same area)");
        } else {
            service.flag(player, "Repetitive spawner activity (" + minutes + "m in same area)");
        }
    }

    private static String zoneKey(Location location) {
        int chunkX = location.getBlockX() >> 4;
        int chunkZ = location.getBlockZ() >> 4;
        return location.getWorld().getName() + ":" + chunkX + ":" + chunkZ;
    }

    private boolean shouldIgnore(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    private boolean miningEnabled() {
        return plugin.getSusConfig().getBoolean("activity.enabled", true)
                && plugin.getSusConfig().getBoolean("activity.mining.enabled", true);
    }

    private boolean spawnerEnabled() {
        return plugin.getSusConfig().getBoolean("activity.enabled", true)
                && plugin.getSusConfig().getBoolean("activity.spawners.enabled", true);
    }

    private long inactivityResetMs() {
        return Math.max(15L, plugin.getSusConfig().getLong("activity.inactivity-reset-seconds", 90L)) * 1000L;
    }

    private int minDurationMinutes() {
        return Math.max(1, plugin.getSusConfig().getInt("activity.min-duration-minutes", 20));
    }

    private int minMiningBreaks() {
        return Math.max(10, plugin.getSusConfig().getInt("activity.mining.min-breaks", 120));
    }

    private int minSpawnerActions() {
        return Math.max(5, plugin.getSusConfig().getInt("activity.spawners.min-interactions", 25));
    }
}
