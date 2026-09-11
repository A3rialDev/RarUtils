package net.rarsmp.rarutils.portal;

import org.bukkit.Location;
import org.bukkit.World;

public final class PortalZone {

    private final String id;
    private final String worldName;
    private final int minX;
    private final int minY;
    private final int minZ;
    private final int maxX;
    private final int maxY;
    private final int maxZ;
    private final Location cornerA;
    private final Location cornerB;

    public PortalZone(String id, Location pos1, Location pos2) {
        this.id = id;
        this.worldName = pos1.getWorld().getName();
        this.cornerA = pos1.clone();
        this.cornerB = pos2.clone();
        minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
        maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());
    }

    public String id() {
        return id;
    }

    public String worldName() {
        return worldName;
    }

    public Location cornerA() {
        return cornerA.clone();
    }

    public Location cornerB() {
        return cornerB.clone();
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

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        if (!location.getWorld().getName().equalsIgnoreCase(worldName)) {
            return false;
        }
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public World world() {
        return cornerA.getWorld();
    }
}
