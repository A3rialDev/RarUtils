package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.SpawnTeleportService;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * When a player enters a spawn (GUARD) zone from outside for the first time this session,
 * snap them to the region center. Leaving and re-entering does not re-center.
 */
public final class GuardSpawnCenterListener implements Listener {

    private final RarUtils plugin;
    /** GUARD region ids the player has already entered this session. */
    private final Map<UUID, Set<String>> visitedGuardSpawns = new ConcurrentHashMap<>();

    public GuardSpawnCenterListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        visitedGuardSpawns.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        checkEnter(event.getPlayer(), event.getFrom(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        checkEnter(event.getPlayer(), event.getFrom(), event.getTo());
    }

    private void checkEnter(Player player, Location from, Location to) {
        if (from == null || to == null) {
            return;
        }
        SpawnTeleportService spawns = plugin.getSpawnTeleportService();
        if (spawns != null && spawns.isRecentSpawnArrival(player)) {
            return;
        }
        FileConfiguration config = plugin.getGuardConfig();
        if (config == null || !config.getBoolean("spawn-center-on-enter.enabled", true)) {
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null || guard.bypasses(player, to)) {
            return;
        }

        GuardRegion fromRegion = guard.guardedAt(from);
        GuardRegion toRegion = guard.guardedAt(to);
        if (toRegion == null) {
            return;
        }
        String regionId = toRegion.id();
        boolean alreadyVisited = hasVisited(player.getUniqueId(), regionId);
        markVisited(player.getUniqueId(), regionId);
        if (fromRegion != null && fromRegion.id().equalsIgnoreCase(regionId)) {
            return;
        }
        if (toRegion.containsHorizontally(from)) {
            return;
        }
        if (alreadyVisited) {
            return;
        }

        Location center = guard.resolveCenter(toRegion);
        if (center == null || center.getWorld() == null) {
            return;
        }
        if (sameBlock(to, center)) {
            return;
        }
        player.teleportAsync(center.clone());
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ()
                && a.getWorld() != null
                && a.getWorld().equals(b.getWorld());
    }

    private boolean hasVisited(UUID uuid, String regionId) {
        Set<String> visited = visitedGuardSpawns.get(uuid);
        return visited != null && visited.contains(regionId.toLowerCase());
    }

    private void markVisited(UUID uuid, String regionId) {
        visitedGuardSpawns.computeIfAbsent(uuid, ignored -> ConcurrentHashMap.newKeySet())
                .add(regionId.toLowerCase());
    }
}
