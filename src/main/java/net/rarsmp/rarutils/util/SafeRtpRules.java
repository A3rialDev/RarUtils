package net.rarsmp.rarutils.util;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Biome;

import java.util.Locale;

/**
 * Shared RTP landing rules: solid natural ground, no oceans/rivers (including
 * frozen ones), no hazards underfoot, sky access in the overworld (never in
 * caves or on top of the nether roof).
 */
public final class SafeRtpRules {

    private SafeRtpRules() {
    }

    /** Hazardous or cheaty ground we never want under a fresh RTP spawn. */
    public static boolean isBadGround(Material below) {
        if (below == Material.LAVA || below == Material.WATER || below == Material.FIRE
                || below == Material.CACTUS || below == Material.MAGMA_BLOCK || below == Material.POWDER_SNOW
                || below == Material.ICE || below == Material.PACKED_ICE || below == Material.BLUE_ICE
                || below == Material.FROSTED_ICE) {
            return true;
        }
        return Tag.LEAVES.isTagged(below);
    }

    /** True when the column at x/z is water (ocean, river, lake) or an aquatic biome. */
    public static boolean isWaterColumn(World world, int x, int z) {
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return false;
        }
        int surface = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
        int floor = world.getHighestBlockYAt(x, z, HeightMap.OCEAN_FLOOR);
        if (surface != floor) {
            return true;
        }
        Biome biome = world.getBiome(x, surface, z);
        String key = biome.getKey().getKey().toUpperCase(Locale.ROOT);
        return key.contains("OCEAN") || key.contains("RIVER");
    }

    /** Overworld spawns must be on the surface — never inside caves or under overhangs. */
    public static boolean hasSkyAccess(Location location) {
        World world = location.getWorld();
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) {
            return true;
        }
        return location.getBlockY() >= world.getHighestBlockYAt(location.getBlockX(), location.getBlockZ());
    }

    /** Nether spawns must stay under the bedrock roof. */
    public static boolean isAboveNetherRoof(World world, int y) {
        return world.getEnvironment() == World.Environment.NETHER && y >= 123;
    }

    /**
     * True when the ground around x/z stays within {@code maxHeightDelta} blocks
     * and has no hazards — used for RTP queue arenas.
     */
    public static boolean isFlatEnough(World world, int centerX, int centerZ, int radius, int maxHeightDelta) {
        if (world == null || radius < 0) {
            return false;
        }
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                if (world.getEnvironment() == World.Environment.NORMAL && isWaterColumn(world, x, z)) {
                    return false;
                }
                int y = world.getHighestBlockYAt(x, z);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
                Material ground = world.getBlockAt(x, y, z).getType();
                if (isBadGround(ground) || !ground.isSolid()) {
                    return false;
                }
            }
        }
        return minY != Integer.MAX_VALUE && (maxY - minY) <= maxHeightDelta;
    }
}
