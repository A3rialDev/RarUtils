package net.rarsmp.rarutils.spawner;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SpawnerService {

    private final RarUtils plugin;
    private final SpawnerRepository repository;
    private int tickTaskId = -1;
    private int saveTaskId = -1;

    public SpawnerService(RarUtils plugin) {
        this.plugin = plugin;
        this.repository = new SpawnerRepository(plugin);
    }

    public void start() {
        repository.load();
        cancelTasks();
        tickTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::tick, 20L, 20L);
        saveTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(
                plugin, () -> plugin.getAsyncExecutor().runAsync(repository::save), 20L * 60L, 20L * 60L);
    }

    public void reload() {
        repository.load();
    }

    public void shutdown() {
        cancelTasks();
        repository.save();
    }

    public SpawnerRepository getRepository() {
        return repository;
    }

    public SpawnerData get(Location location) {
        return repository.get(location);
    }

    public SpawnerData register(Location location, EntityType type) {
        SpawnerData data = repository.getOrCreate(location, type);
        data.setEntityType(type);
        syncBlockType(location, type);
        if (data.getCount() <= 0) {
            data.setCount(1);
        }
        return data;
    }

    public void remove(Location location) {
        repository.remove(location);
    }

    public boolean tryStackSpawner(Player player, Location location, EntityType incomingType) {
        SpawnerData data = repository.get(location);
        if (data == null) {
            return false;
        }
        if (data.getEntityType() != incomingType) {
            return false;
        }
        data.addCount(1);
        syncBlockType(location, data.getEntityType());
        return true;
    }

    public boolean hasSilkTouch(ItemStack tool) {
        return tool != null && tool.containsEnchantment(Enchantment.SILK_TOUCH);
    }

    public int maxStorageStacks() {
        return Math.max(1, plugin.getSpawnersConfig().getInt("settings.max-storage-stacks", 54));
    }

    public int maxStorageItems() {
        return maxStorageStacks() * 64;
    }

    public int countStorageItems(SpawnerData data) {
        int total = 0;
        for (ItemStack item : data.getStorage()) {
            if (item != null && !item.getType().isAir()) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public int countStorageStacks(SpawnerData data) {
        int stacks = 0;
        for (ItemStack item : data.getStorage()) {
            if (item != null && !item.getType().isAir()) {
                stacks++;
            }
        }
        return stacks;
    }

    public int fillPercent(SpawnerData data) {
        int max = maxStorageItems();
        if (max <= 0) {
            return 100;
        }
        return (int) Math.min(100, Math.round((countStorageItems(data) * 100.0) / max));
    }

    public boolean isStorageFull(SpawnerData data) {
        return countStorageStacks(data) >= maxStorageStacks()
                && countStorageItems(data) >= maxStorageItems();
    }

    public String prettyEntityName(EntityType type) {
        if (type == null) {
            return "Unknown";
        }
        String raw = type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        StringBuilder out = new StringBuilder();
        for (String word : raw.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    public double calculateSellValue(SpawnerData data) {
        double total = 0.0;
        for (ItemStack item : data.getStorage()) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            double price = plugin.getSellPriceService().getPrice(item.getType());
            if (price > 0.0) {
                total += price * item.getAmount();
            }
        }
        return total;
    }

    public void clearStorage(SpawnerData data) {
        data.getStorage().clear();
    }

    public List<ItemStack> dropAllStorage(SpawnerData data) {
        List<ItemStack> items = new ArrayList<>(data.getStorage());
        data.getStorage().clear();
        return items;
    }

    public int storageSlotsPerPage() {
        return Math.max(1, plugin.getSpawnersConfig().getInt("settings.storage-slots-per-page", 45));
    }

    public int maxSpawnerCount() {
        return Math.max(1, plugin.getSpawnersConfig().getInt("settings.max-spawner-count", 1000));
    }

    public int clearNearby(Player player) {
        Location center = player.getLocation();
        String worldName = center.getWorld().getName();
        double radius = Math.max(1.0, plugin.getSpawnersConfig().getDouble("settings.clear-radius", 48));
        double radiusSq = radius * radius;
        int cleared = 0;
        for (SpawnerData data : new ArrayList<>(repository.all())) {
            Location loc = SpawnerLocationUtil.parse(data.getLocationKey(), center.getWorld());
            if (loc == null || loc.getWorld() == null || !worldName.equals(loc.getWorld().getName())) {
                continue;
            }
            if (center.distanceSquared(loc) > radiusSq) {
                continue;
            }
            if (plugin.getSpawnStashService() != null
                    && plugin.getSpawnStashService().getRepository().isProtectedBlock(
                    worldName, loc.getBlockX(), loc.getBlockY(), loc.getBlockZ())) {
                continue;
            }
            loc.getBlock().setType(Material.AIR);
            repository.remove(loc);
            cleared++;
        }
        return cleared;
    }

    public void syncStoragePage(SpawnerData data, org.bukkit.inventory.Inventory inventory, int page) {
        int perPage = storageSlotsPerPage();
        List<ItemStack> storage = data.getStorage();
        int from = page * perPage;
        int to = Math.min(from + perPage, storage.size());
        if (from < storage.size()) {
            storage.subList(from, to).clear();
        }

        List<ItemStack> pageItems = new ArrayList<>();
        for (int slot = 0; slot < perPage; slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && !item.getType().isAir()) {
                pageItems.add(item.clone());
            }
        }
        storage.addAll(from, pageItems);
    }

    public void syncBlockType(Location location, EntityType type) {
        Block block = location.getBlock();
        if (block.getType() != Material.SPAWNER) {
            return;
        }
        if (block.getState() instanceof CreatureSpawner spawner) {
            spawner.setSpawnedType(type);
            spawner.update(true, false);
        }
    }

    public EntityType readBlockType(Location location) {
        Block block = location.getBlock();
        if (block.getType() != Material.SPAWNER) {
            return null;
        }
        if (block.getState() instanceof CreatureSpawner spawner) {
            EntityType type = spawner.getSpawnedType();
            return type != null && type != EntityType.UNKNOWN ? type : null;
        }
        return null;
    }

    private void tick() {
        FileConfiguration config = plugin.getSpawnersConfig();
        int baseTicks = Math.max(20, config.getInt("settings.generation-interval-ticks", 200));
        for (SpawnerData spawner : repository.all()) {
            if (spawner.getCount() <= 0) {
                continue;
            }
            if (!SpawnerDropTable.supports(spawner.getEntityType())) {
                continue;
            }
            if (isStorageFull(spawner)) {
                continue;
            }
            int speed = Math.max(1, spawner.getCount());
            spawner.setTickAccumulator(spawner.getTickAccumulator() + 20);
            int required = Math.max(20, baseTicks / speed);
            if (spawner.getTickAccumulator() < required) {
                continue;
            }
            spawner.setTickAccumulator(0);
            SpawnerDropTable.rollDrops(spawner);
        }
    }

    private void cancelTasks() {
        if (tickTaskId != -1) {
            Bukkit.getScheduler().cancelTask(tickTaskId);
            tickTaskId = -1;
        }
        if (saveTaskId != -1) {
            Bukkit.getScheduler().cancelTask(saveTaskId);
            saveTaskId = -1;
        }
    }
}
