package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class SpawnStashRepository {

    private final RarUtils plugin;
    private final File file;
    private final Map<Integer, SpawnStashData> stashes = new HashMap<>();
    private final Map<String, Integer> blockIndex = new HashMap<>();
    private int nextId = 1;

    public SpawnStashRepository(RarUtils plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/spawn-stashes.yml");
    }

    public void load() {
        stashes.clear();
        blockIndex.clear();
        nextId = 1;
        if (!file.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        nextId = config.getInt("next-id", 1);
        if (config.getConfigurationSection("stashes") == null) {
            return;
        }
        for (String key : config.getConfigurationSection("stashes").getKeys(false)) {
            String path = "stashes." + key;
            long expiresAt = config.getLong(path + ".expires-at", 0L);
            if (expiresAt <= 0L) {
                expiresAt = System.currentTimeMillis()
                        + plugin.getSecurityConfig().getLong("spawn-stash.expiry-minutes", 30L) * 60_000L;
            }
            SpawnStashData stash = new SpawnStashData(
                    config.getInt(path + ".id"),
                    config.getString(path + ".world", "world"),
                    config.getInt(path + ".x"),
                    config.getInt(path + ".y"),
                    config.getInt(path + ".z"),
                    config.getInt(path + ".spawners", 1),
                    expiresAt);
            for (String block : config.getStringList(path + ".blocks")) {
                stash.getProtectedBlocks().add(block);
                blockIndex.put(stash.getWorldName() + ":" + block, stash.getId());
            }
            if (config.getConfigurationSection(path + ".original-blocks") != null) {
                for (String blockKey : config.getConfigurationSection(path + ".original-blocks").getKeys(false)) {
                    stash.getOriginalBlocks().put(blockKey,
                            config.getString(path + ".original-blocks." + blockKey));
                }
            }
            for (String uuid : config.getStringList(path + ".frames")) {
                try {
                    stash.getFrameEntities().add(UUID.fromString(uuid));
                } catch (IllegalArgumentException ignored) {
                }
            }
            stashes.put(stash.getId(), stash);
        }
    }

    public void save() {
        FileConfiguration config = new YamlConfiguration();
        config.set("next-id", nextId);
        for (SpawnStashData stash : stashes.values()) {
            String path = "stashes." + stash.getId();
            config.set(path + ".id", stash.getId());
            config.set(path + ".world", stash.getWorldName());
            config.set(path + ".x", stash.getCenterX());
            config.set(path + ".y", stash.getCenterY());
            config.set(path + ".z", stash.getCenterZ());
            config.set(path + ".spawners", stash.getSpawnerCount());
            config.set(path + ".expires-at", stash.getExpiresAt());
            config.set(path + ".blocks", new ArrayList<>(stash.getProtectedBlocks()));
            for (Map.Entry<String, String> entry : stash.getOriginalBlocks().entrySet()) {
                config.set(path + ".original-blocks." + entry.getKey(), entry.getValue());
            }
            List<String> frames = new ArrayList<>();
            for (UUID uuid : stash.getFrameEntities()) {
                frames.add(uuid.toString());
            }
            config.set(path + ".frames", frames);
        }
        try {
            file.getParentFile().mkdirs();
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to save spawn stashes", ex);
        }
    }

    public SpawnStashData register(SpawnStashData stash) {
        stashes.put(stash.getId(), stash);
        indexStash(stash);
        return stash;
    }

    private void indexStash(SpawnStashData stash) {
        for (String block : stash.getProtectedBlocks()) {
            blockIndex.put(stash.getWorldName() + ":" + block, stash.getId());
        }
    }

    public SpawnStashData createPending(String worldName, int x, int y, int z, int spawnerCount, long expiresAt) {
        SpawnStashData stash = new SpawnStashData(nextId++, worldName, x, y, z, spawnerCount, expiresAt);
        return register(stash);
    }

    public SpawnStashData get(int id) {
        return stashes.get(id);
    }

    public Collection<SpawnStashData> all() {
        return stashes.values();
    }

    public boolean isProtectedBlock(String worldName, int x, int y, int z) {
        return blockIndex.containsKey(worldName + ":" + SpawnStashData.blockKey(x, y, z));
    }

    public int count() {
        return stashes.size();
    }

    public void remove(int id) {
        SpawnStashData stash = stashes.remove(id);
        if (stash == null) {
            return;
        }
        for (String block : stash.getProtectedBlocks()) {
            blockIndex.remove(stash.getWorldName() + ":" + block);
        }
    }
}
