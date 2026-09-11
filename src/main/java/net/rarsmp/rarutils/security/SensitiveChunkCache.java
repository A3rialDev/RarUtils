package net.rarsmp.rarutils.security;

import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bounded LRU cache of sensitive block positions per chunk.
 * Scans run off-thread from a main-thread {@link ChunkSnapshot} only.
 */
final class SensitiveChunkCache {

    private final Map<String, ChunkIndex> cache;
    private final Set<String> building = ConcurrentHashMap.newKeySet();

    SensitiveChunkCache(int maxEntries) {
        int cap = Math.max(256, maxEntries);
        cache = Collections.synchronizedMap(new LinkedHashMap<>(cap, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, ChunkIndex> eldest) {
                return size() > cap;
            }
        });
    }

    ChunkIndex getIfPresent(Chunk chunk) {
        return cache.get(key(chunk));
    }

    ChunkIndex getOrBuildSync(Chunk chunk, FileConfiguration config) {
        String cacheKey = key(chunk);
        ChunkIndex existing = cache.get(cacheKey);
        if (existing != null) {
            return existing;
        }
        ChunkIndex built = scanSync(chunk, config);
        cache.put(cacheKey, built);
        return built;
    }

    boolean markBuilding(String cacheKey) {
        return building.add(cacheKey);
    }

    void finishBuilding(String cacheKey, ChunkIndex index) {
        building.remove(cacheKey);
        if (index != null) {
            cache.put(cacheKey, index);
        }
    }

    boolean isBuilding(String cacheKey) {
        return building.contains(cacheKey);
    }

    void invalidate(Chunk chunk) {
        String cacheKey = key(chunk);
        cache.remove(cacheKey);
        building.remove(cacheKey);
    }

    void clear() {
        cache.clear();
        building.clear();
    }

    static ChunkIndex scanSnapshot(ChunkSnapshot snapshot, int baseX, int baseZ, int worldMin, int worldMax,
            FileConfiguration config) {
        int minY = Math.max(worldMin, config.getInt("anti-xray.min-y", worldMin));
        int maxY = Math.min(worldMax, config.getInt("anti-xray.max-y", worldMax));
        boolean sensitiveOnly = config.getBoolean("anti-freecam.sensitive-only", true);

        List<Long> sensitive = new ArrayList<>();
        for (int y = minY; y <= maxY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    Material type = snapshot.getBlockType(x, y, z);
                    if (type.isAir() || !isSensitive(type, sensitiveOnly)) {
                        continue;
                    }
                    sensitive.add(ObfuscationService.pack(baseX + x, y, baseZ + z));
                }
            }
        }
        if (sensitive.isEmpty()) {
            return ChunkIndex.EMPTY;
        }
        return new ChunkIndex(toArray(sensitive));
    }

    static ChunkIndex scanSync(Chunk chunk, FileConfiguration config) {
        if (!chunk.isLoaded()) {
            return ChunkIndex.EMPTY;
        }
        ChunkSnapshot snapshot = chunk.getChunkSnapshot(true, false, false);
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        World world = chunk.getWorld();
        return scanSnapshot(snapshot, baseX, baseZ, world.getMinHeight(), world.getMaxHeight() - 1, config);
    }

    private static long[] toArray(List<Long> values) {
        long[] array = new long[values.size()];
        for (int i = 0; i < values.size(); i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    private static boolean isSensitive(Material type, boolean sensitiveOnly) {
        if (!sensitiveOnly) {
            return !type.isAir();
        }
        String name = type.name();
        if (name.contains("AMETHYST")) {
            return false;
        }
        return name.endsWith("_ORE")
                || name.contains("RAW_")
                || type == Material.ANCIENT_DEBRIS
                || type == Material.SPAWNER
                || type == Material.CHEST
                || type == Material.TRAPPED_CHEST
                || type == Material.BARREL
                || name.contains("SHULKER_BOX");
    }

    static String key(Chunk chunk) {
        World world = chunk.getWorld();
        return world.getUID() + ":" + chunk.getX() + "," + chunk.getZ();
    }

    record ChunkIndex(long[] sensitive) {
        static final ChunkIndex EMPTY = new ChunkIndex(new long[0]);
    }
}
