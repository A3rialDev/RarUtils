package net.rarsmp.rarutils.spawner;

import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class SpawnerData {

    private final String locationKey;
    private EntityType entityType;
    private int count;
    private final List<ItemStack> storage = new ArrayList<>();
    private int storedXp;
    private int tickAccumulator;

    public SpawnerData(Location location, EntityType entityType) {
        this.locationKey = SpawnerLocationUtil.key(location);
        this.entityType = entityType;
        this.count = 1;
    }

    public SpawnerData(String locationKey, EntityType entityType, int count, int storedXp, List<ItemStack> storage) {
        this.locationKey = locationKey;
        this.entityType = entityType;
        this.count = Math.max(1, count);
        this.storedXp = Math.max(0, storedXp);
        if (storage != null) {
            this.storage.addAll(storage);
        }
    }

    public String getLocationKey() {
        return locationKey;
    }

    public EntityType getEntityType() {
        return entityType;
    }

    public void setEntityType(EntityType entityType) {
        this.entityType = entityType;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = Math.max(0, count);
    }

    public void addCount(int amount) {
        this.count = Math.max(0, this.count + amount);
    }

    public List<ItemStack> getStorage() {
        return storage;
    }

    public int getStoredXp() {
        return storedXp;
    }

    public void addStoredXp(int xp) {
        storedXp = Math.max(0, storedXp + xp);
    }

    public int claimStoredXp() {
        int xp = storedXp;
        storedXp = 0;
        return xp;
    }

    public int getTickAccumulator() {
        return tickAccumulator;
    }

    public void setTickAccumulator(int tickAccumulator) {
        this.tickAccumulator = tickAccumulator;
    }

    public Location parseLocation(org.bukkit.World world) {
        return SpawnerLocationUtil.parse(locationKey, world);
    }
}
