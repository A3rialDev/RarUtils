package net.rarsmp.rarutils.security;

import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

final class SensitiveChunkCache {

    private final Map<String, ChunkIndex> cache = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<ChunkIndex>> building = new ConcurrentHashMap<>();

    ChunkIndex getIfPresent(Chunk chunk) {
        return cache.get(key(chunk));
    }

    CompletableFuture<ChunkIndex> getOrBuild(Chunk chunk, FileConfiguration config) {
        String key = key(chunk);
        ChunkIndex existing = cache.get(key);
        if (existing != null) {
            return CompletableFuture.completedFuture(existing);
        }
        return building.computeIfAbsent(key, ignored -> CompletableFuture
                .supplyAsync(() -> scan(chunk, config))
                .whenComplete((index, error) -> {
                    building.remove(key);
                    if (index != null) {
                        cache.put(key, index);
                    }
                }));
    }

    void invalidate(Chunk chunk) {
        String key = key(chunk);
        cache.remove(key);
        building.remove(key);
    }

    void clear() {
        cache.clear();
        building.clear();
    }

    private static ChunkIndex scan(Chunk chunk, FileConfiguration config) {
        if (!chunk.isLoaded()) {
            return ChunkIndex.EMPTY;
        }
        int minY = config.getInt("anti-xray.min-y", -64);
        int maxY = config.getInt("anti-xray.max-y", 64);
        boolean fakeOres = config.getBoolean("anti-xray.fake-ores.enabled", true);
        int sparseStep = Math.max(2, config.getInt("anti-xray.fake-ores.sparse-step", 4));
        boolean sensitiveOnly = config.getBoolean("anti-freecam.sensitive-only", true);

        ChunkSnapshot snapshot = chunk.getChunkSnapshot();
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        List<Long> sensitive = new ArrayList<>();
        List<Long> stone = new ArrayList<>();

        for (int y = minY; y <= maxY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    Material type = snapshot.getBlockType(x, y, z);
                    if (type.isAir()) {
                        continue;
                    }
                    int worldX = baseX + x;
                    int worldZ = baseZ + z;
                    long packed = ObfuscationService.pack(worldX, y, worldZ);
                    if (isSensitive(type, sensitiveOnly)) {
                        sensitive.add(packed);
                    } else if (fakeOres && isStoneLike(type)
                            && Math.floorMod(worldX + y + worldZ, sparseStep) == 0) {
                        stone.add(packed);
                    }
                }
            }
        }
        return new ChunkIndex(toArray(sensitive), toArray(stone));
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
        return name.endsWith("_ORE")
                || name.contains("RAW_")
                || type == Material.ANCIENT_DEBRIS
                || type == Material.SPAWNER
                || type == Material.CHEST
                || type == Material.TRAPPED_CHEST
                || type == Material.BARREL
                || type == Material.AMETHYST_BLOCK
                || type == Material.BUDDING_AMETHYST
                || name.contains("SHULKER_BOX");
    }

    private static boolean isStoneLike(Material type) {
        return type == Material.STONE
                || type == Material.DEEPSLATE
                || type == Material.TUFF
                || type == Material.GRANITE
                || type == Material.DIORITE
                || type == Material.ANDESITE
                || type == Material.CALCITE
                || type == Material.SMOOTH_BASALT
                || type == Material.NETHERRACK
                || type == Material.END_STONE;
    }

    private static String key(Chunk chunk) {
        return chunk.getWorld().getName() + ":" + chunk.getX() + "," + chunk.getZ();
    }

    record ChunkIndex(long[] sensitive, long[] stone) {
        static final ChunkIndex EMPTY = new ChunkIndex(new long[0], new long[0]);
    }
}
