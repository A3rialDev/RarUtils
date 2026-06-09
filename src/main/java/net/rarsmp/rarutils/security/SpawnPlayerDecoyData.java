package net.rarsmp.rarutils.security;

import org.bukkit.Location;

import java.util.UUID;

public final class SpawnPlayerDecoyData {

    private final int id;
    private final UUID entityId;
    private final String displayName;
    private final String worldName;
    private final int x;
    private final int y;
    private final int z;
    private final long expiresAtMillis;

    public SpawnPlayerDecoyData(int id, UUID entityId, String displayName, Location location, long expiresAtMillis) {
        this.id = id;
        this.entityId = entityId;
        this.displayName = displayName;
        this.worldName = location.getWorld() != null ? location.getWorld().getName() : "world";
        this.x = location.getBlockX();
        this.y = location.getBlockY();
        this.z = location.getBlockZ();
        this.expiresAtMillis = expiresAtMillis;
    }

    public int id() {
        return id;
    }

    public UUID entityId() {
        return entityId;
    }

    public String displayName() {
        return displayName;
    }

    public String worldName() {
        return worldName;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    public long expiresAtMillis() {
        return expiresAtMillis;
    }

    public long remainingSeconds() {
        return Math.max(0L, (expiresAtMillis - System.currentTimeMillis() + 999L) / 1000L);
    }
}
