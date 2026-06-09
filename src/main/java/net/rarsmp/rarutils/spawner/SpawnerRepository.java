package net.rarsmp.rarutils.spawner;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class SpawnerRepository {

    private final RarUtils plugin;
    private final File file;
    private final Map<String, SpawnerData> cache = new ConcurrentHashMap<>();

    public SpawnerRepository(RarUtils plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/spawners-data.yml");
    }

    public void load() {
        cache.clear();
        if (!file.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = config.getConfigurationSection("spawners");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            EntityType type;
            try {
                type = EntityType.valueOf(section.getString("type", "PIG").toUpperCase());
            } catch (IllegalArgumentException ex) {
                continue;
            }
            int count = section.getInt("count", 1);
            int xp = section.getInt("xp", 0);
            List<ItemStack> storage = new ArrayList<>();
            List<?> rawStorage = section.getList("storage");
            if (rawStorage != null) {
                for (Object entry : rawStorage) {
                    if (entry instanceof ItemStack item && !item.getType().isAir()) {
                        storage.add(item);
                    }
                }
            }
            cache.put(key, new SpawnerData(key, type, count, xp, storage));
        }
    }

    public void save() {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        FileConfiguration config = new YamlConfiguration();
        for (SpawnerData spawner : cache.values()) {
            String path = "spawners." + spawner.getLocationKey();
            config.set(path + ".type", spawner.getEntityType().name());
            config.set(path + ".count", spawner.getCount());
            config.set(path + ".xp", spawner.getStoredXp());
            config.set(path + ".storage", new ArrayList<>(spawner.getStorage()));
        }
        try {
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save spawners: " + ex.getMessage());
        }
    }

    public SpawnerData get(Location location) {
        return cache.get(SpawnerLocationUtil.key(location));
    }

    public SpawnerData getOrCreate(Location location, EntityType type) {
        String key = SpawnerLocationUtil.key(location);
        return cache.computeIfAbsent(key, ignored -> new SpawnerData(location, type));
    }

    public void remove(Location location) {
        cache.remove(SpawnerLocationUtil.key(location));
    }

    public Collection<SpawnerData> all() {
        return Collections.unmodifiableCollection(cache.values());
    }
}
