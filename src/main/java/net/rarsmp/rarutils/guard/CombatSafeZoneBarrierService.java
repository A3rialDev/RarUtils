package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side red glass walls on combat-protected guard zones (CelestCombat-style).
 */
public final class CombatSafeZoneBarrierService {

    private final RarUtils plugin;
    private final Map<UUID, Set<Long>> shownBlocks = new ConcurrentHashMap<>();
    private volatile boolean enabled = true;
    private volatile int renderDistance = 32;
    private volatile Material barrierMaterial = Material.RED_STAINED_GLASS;
    private BukkitTask updateTask;

    public CombatSafeZoneBarrierService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration config = plugin.getCombatConfig();
        enabled = config.getBoolean("safe-zone-barrier.enabled", true);
        renderDistance = Math.max(8, config.getInt("safe-zone-barrier.render-distance", 32));
        Material material = Material.matchMaterial(
                config.getString("safe-zone-barrier.block-material", "RED_STAINED_GLASS"));
        barrierMaterial = material == null || material.isAir() ? Material.RED_STAINED_GLASS : material;
        restartUpdateTask();
    }

    public void start() {
        restartUpdateTask();
    }

    private void restartUpdateTask() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        if (!enabled) {
            return;
        }
        long ticks = Math.max(2L, plugin.getCombatConfig().getLong("safe-zone-barrier.update-interval-ticks", 5L));
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (plugin.getCombatService() == null) {
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (plugin.getCombatService().isInCombat(player)) {
                    refresh(player);
                } else {
                    clear(player);
                }
            }
        }, ticks, ticks);
    }

    public void shutdown() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        for (UUID uuid : new HashSet<>(shownBlocks.keySet())) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null && player.isOnline()) {
                clear(player);
            }
        }
        shownBlocks.clear();
    }

    public void clear(Player player) {
        if (player == null) {
            return;
        }
        Set<Long> previous = shownBlocks.remove(player.getUniqueId());
        if (previous == null || previous.isEmpty()) {
            return;
        }
        World world = player.getWorld();
        Location reusable = new Location(world, 0, 0, 0);
        for (long packed : previous) {
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);
            reusable.set(x, y, z);
            player.sendBlockChange(reusable, world.getBlockAt(x, y, z).getBlockData());
        }
    }

    public void refresh(Player player) {
        if (!enabled || player == null || !player.isOnline()) {
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null || plugin.getCombatService() == null) {
            return;
        }
        if (!plugin.getCombatService().isInCombat(player)
                || plugin.getCombatService().canBypassCombat(player)) {
            clear(player);
            return;
        }

        Set<Long> desired = new HashSet<>();
        int y = player.getLocation().getBlockY();
        BlockData glass = barrierMaterial.createBlockData();
        Location reusable = new Location(player.getWorld(), 0, y, 0);

        for (GuardRegion region : guard.allRegions()) {
            if (!shouldShowBarrier(player, guard, region, y)) {
                continue;
            }
            appendFace(player, region, y, glass, reusable, desired);
        }

        UUID uuid = player.getUniqueId();
        Set<Long> previous = shownBlocks.getOrDefault(uuid, Set.of());
        for (long packed : previous) {
            if (!desired.contains(packed)) {
                int x = unpackX(packed);
                int py = unpackY(packed);
                int z = unpackZ(packed);
                reusable.set(x, py, z);
                player.sendBlockChange(reusable, player.getWorld().getBlockAt(x, py, z).getBlockData());
            }
        }
        for (long packed : desired) {
            if (!previous.contains(packed)) {
                reusable.set(unpackX(packed), unpackY(packed), unpackZ(packed));
                player.sendBlockChange(reusable, glass);
            }
        }
        if (desired.isEmpty()) {
            shownBlocks.remove(uuid);
        } else {
            shownBlocks.put(uuid, desired);
        }
    }

    private boolean shouldShowBarrier(Player player, GuardService guard, GuardRegion region, int y) {
        if (region.type() == GuardZoneType.RTP || region.wholeWorld() || !region.isBounded()) {
            return false;
        }
        if (guard.settings(region.id()).allowPvp()) {
            return false;
        }
        Location location = player.getLocation();
        if (!location.getWorld().getName().equalsIgnoreCase(region.worldName())) {
            return false;
        }
        if (region.contains(location)) {
            return false;
        }
        if (y < region.minBlockY() || y > region.maxBlockY()) {
            return false;
        }
        return horizontalDistanceToRegion(location, region) <= renderDistance;
    }

    private void appendFace(Player player, GuardRegion region, int y, BlockData glass,
                            Location reusable, Set<Long> desired) {
        int minX = region.minBlockX();
        int maxX = region.maxBlockX();
        int minZ = region.minBlockZ();
        int maxZ = region.maxBlockZ();
        int px = player.getLocation().getBlockX();
        int pz = player.getLocation().getBlockZ();
        int distSq = renderDistance * renderDistance;

        for (int z = minZ; z <= maxZ; z++) {
            addIfNear(desired, minX, y, z, px, pz, distSq);
            if (maxX != minX) {
                addIfNear(desired, maxX, y, z, px, pz, distSq);
            }
        }
        for (int x = minX + 1; x < maxX; x++) {
            addIfNear(desired, x, y, minZ, px, pz, distSq);
            if (maxZ != minZ) {
                addIfNear(desired, x, y, maxZ, px, pz, distSq);
            }
        }
    }

    private static void addIfNear(Set<Long> desired, int x, int y, int z, int px, int pz, int distSq) {
        int dx = x - px;
        int dz = z - pz;
        if (dx * dx + dz * dz > distSq) {
            return;
        }
        desired.add(pack(x, y, z));
    }

    static int horizontalDistanceToRegion(Location location, GuardRegion region) {
        int x = location.getBlockX();
        int z = location.getBlockZ();
        int dx = 0;
        if (x < region.minBlockX()) {
            dx = region.minBlockX() - x;
        } else if (x > region.maxBlockX()) {
            dx = x - region.maxBlockX();
        }
        int dz = 0;
        if (z < region.minBlockZ()) {
            dz = region.minBlockZ() - z;
        } else if (z > region.maxBlockZ()) {
            dz = z - region.maxBlockZ();
        }
        return (int) Math.sqrt((double) dx * dx + (double) dz * dz);
    }

    static boolean wouldEnterCombatProtectedZone(GuardService guard, Location from, Location to) {
        if (from == null || to == null || guard == null) {
            return false;
        }
        GuardRegion toRegion = guard.combatProtectedRegionAt(to);
        if (toRegion == null) {
            return false;
        }
        GuardRegion fromRegion = guard.combatProtectedRegionAt(from);
        if (fromRegion != null && fromRegion.id().equalsIgnoreCase(toRegion.id())) {
            return false;
        }
        return fromRegion == null;
    }

    private static long pack(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) y & 0xFFFL) << 26 | ((long) z & 0x3FFFFFFL);
    }

    private static int unpackX(long packed) {
        return (int) (packed >> 38);
    }

    private static int unpackY(long packed) {
        return (int) ((packed >> 26) & 0xFFF);
    }

    private static int unpackZ(long packed) {
        return (int) (packed & 0x3FFFFFF);
    }
}
