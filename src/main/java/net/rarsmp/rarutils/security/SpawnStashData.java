package net.rarsmp.rarutils.security;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SpawnStashData {

    private final int id;
    private final String worldName;
    private final int centerX;
    private final int centerY;
    private final int centerZ;
    private final int spawnerCount;
    private final long createdAt;
    private final long expiresAt;
    private final Set<String> protectedBlocks = new HashSet<>();
    private final Map<String, String> originalBlocks = new HashMap<>();
    private final List<UUID> frameEntities = new ArrayList<>();

    public SpawnStashData(int id, String worldName, int centerX, int centerY, int centerZ,
                          int spawnerCount, long expiresAt) {
        this.id = id;
        this.worldName = worldName;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.spawnerCount = spawnerCount;
        this.createdAt = System.currentTimeMillis();
        this.expiresAt = expiresAt;
    }

    public int getId() {
        return id;
    }

    public String getWorldName() {
        return worldName;
    }

    public int getCenterX() {
        return centerX;
    }

    public int getCenterY() {
        return centerY;
    }

    public int getCenterZ() {
        return centerZ;
    }

    public int getSpawnerCount() {
        return spawnerCount;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() >= expiresAt;
    }

    public long millisUntilExpiry() {
        return Math.max(0L, expiresAt - System.currentTimeMillis());
    }

    public Set<String> getProtectedBlocks() {
        return protectedBlocks;
    }

    public Map<String, String> getOriginalBlocks() {
        return originalBlocks;
    }

    public List<UUID> getFrameEntities() {
        return frameEntities;
    }

    public void snapshotBlock(int x, int y, int z, String materialName) {
        String key = blockKey(x, y, z);
        originalBlocks.putIfAbsent(key, materialName);
    }

    public void trackBlock(int x, int y, int z) {
        protectedBlocks.add(blockKey(x, y, z));
    }

    public void trackFrame(UUID entityId) {
        if (entityId != null) {
            frameEntities.add(entityId);
        }
    }

    public boolean isProtected(int x, int y, int z) {
        return protectedBlocks.contains(blockKey(x, y, z));
    }

    public Location center(World world) {
        return new Location(world, centerX + 0.5, centerY + 0.5, centerZ + 0.5);
    }

    public static String blockKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }
}
