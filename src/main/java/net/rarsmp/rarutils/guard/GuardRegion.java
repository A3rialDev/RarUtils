package net.rarsmp.rarutils.guard;

import org.bukkit.Location;
import org.bukkit.World;

public final class GuardRegion {

    private final String id;
    private final String worldName;
    private final GuardZoneType type;
    private final boolean wholeWorld;
    private final int minX;
    private final int minY;
    private final int minZ;
    private final int maxX;
    private final int maxY;
    private final int maxZ;
    private final Location cornerA;
    private final Location cornerB;

    public GuardRegion(
            String id,
            String worldName,
            GuardZoneType type,
            boolean wholeWorld,
            Location pos1,
            Location pos2
    ) {
        this.id = id;
        this.worldName = worldName;
        this.type = type;
        this.wholeWorld = wholeWorld;
        this.cornerA = pos1 != null ? pos1.clone() : null;
        this.cornerB = pos2 != null ? pos2.clone() : null;
        if (wholeWorld || pos1 == null || pos2 == null) {
            minX = minY = minZ = 0;
            maxX = maxY = maxZ = 0;
        } else {
            minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
            minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
            minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
            maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
            maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
            maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());
        }
    }

    public String id() {
        return id;
    }

    public String worldName() {
        return worldName;
    }

    public GuardZoneType type() {
        return type;
    }

    public boolean wholeWorld() {
        return wholeWorld;
    }

    /** True when the region has explicit pos1/pos2 bounds (not whole-world). */
    public boolean isBounded() {
        return !wholeWorld && cornerA != null && cornerB != null;
    }

    public int minBlockX() {
        return minX;
    }

    public int maxBlockX() {
        return maxX;
    }

    public int minBlockY() {
        return minY;
    }

    public int maxBlockY() {
        return maxY;
    }

    public int minBlockZ() {
        return minZ;
    }

    public int maxBlockZ() {
        return maxZ;
    }

    public Location cornerA() {
        return cornerA != null ? cornerA.clone() : null;
    }

    public Location cornerB() {
        return cornerB != null ? cornerB.clone() : null;
    }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        if (!location.getWorld().getName().equalsIgnoreCase(worldName)) {
            return false;
        }
        if (wholeWorld) {
            return true;
        }
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    /** Same region footprint on X/Z only — flying above/below the cuboid still counts as inside. */
    public boolean containsHorizontally(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        if (!location.getWorld().getName().equalsIgnoreCase(worldName)) {
            return false;
        }
        if (wholeWorld) {
            return true;
        }
        int x = location.getBlockX();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public Location resolveCenter(World world, Location storedCenter) {
        if (storedCenter != null && storedCenter.getWorld() != null) {
            return storedCenter.clone();
        }
        if (world == null) {
            return null;
        }
        if (wholeWorld) {
            return world.getSpawnLocation().clone();
        }
        double x = (minX + maxX) / 2.0 + 0.5;
        double z = (minZ + maxZ) / 2.0 + 0.5;
        int surfaceY = world.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z)) + 1;
        int y = Math.max(minY, Math.min(maxY, surfaceY));
        return new Location(world, x, y, z);
    }

    public Location randomLocation(World world) {
        if (world == null) {
            return null;
        }
        if (wholeWorld) {
            int x = (int) ((Math.random() - 0.5) * 1000);
            int z = (int) ((Math.random() - 0.5) * 1000);
            return new Location(world, x + 0.5, world.getHighestBlockYAt(x, z) + 1.0, z + 0.5);
        }
        int x = minX + (int) (Math.random() * (maxX - minX + 1));
        int z = minZ + (int) (Math.random() * (maxZ - minZ + 1));
        int y = world.getHighestBlockYAt(x, z) + 1;
        y = Math.max(minY, Math.min(maxY, y));
        return new Location(world, x + 0.5, y, z + 0.5);
    }
}
