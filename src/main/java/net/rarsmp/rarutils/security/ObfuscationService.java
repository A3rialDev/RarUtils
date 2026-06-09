package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ObfuscationService {

    private static final Material[] DEFAULT_FAKE_ORES = {
            Material.COAL_ORE,
            Material.DEEPSLATE_COAL_ORE,
            Material.IRON_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.COPPER_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.GOLD_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.REDSTONE_ORE,
            Material.DEEPSLATE_REDSTONE_ORE,
            Material.LAPIS_ORE,
            Material.DEEPSLATE_LAPIS_ORE,
            Material.DIAMOND_ORE,
            Material.DEEPSLATE_DIAMOND_ORE,
            Material.EMERALD_ORE,
            Material.DEEPSLATE_EMERALD_ORE
    };

    private final RarUtils plugin;
    private final SensitiveChunkCache chunkCache = new SensitiveChunkCache();
    private final Map<UUID, Map<Long, BlockData>> sentCache = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerObfuscationState> playerStates = new ConcurrentHashMap<>();
    private final int serverSalt;
    private BukkitTask applyTask;
    private int cleanupCursor;

    public ObfuscationService(RarUtils plugin) {
        this.plugin = plugin;
        this.serverSalt = (int) (System.nanoTime() ^ plugin.getServer().getPort());
    }

    public void start() {
        stop();
        if (!plugin.getSecurityConfig().getBoolean("anti-xray.enabled", true)
                && !plugin.getSecurityConfig().getBoolean("anti-freecam.enabled", true)) {
            return;
        }
        int interval = Math.max(2, plugin.getSecurityConfig().getInt("anti-xray.apply-interval-ticks", 4));
        applyTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::processApplyQueues, interval, interval);
    }

    public void stop() {
        if (applyTask != null) {
            applyTask.cancel();
            applyTask = null;
        }
        sentCache.clear();
        playerStates.clear();
        chunkCache.clear();
    }

    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        sentCache.remove(uuid);
        playerStates.remove(uuid);
    }

    public void invalidateChunk(Chunk chunk) {
        chunkCache.invalidate(chunk);
    }

    public void markVisited(Player player) {
        scheduleRefresh(player, true);
    }

    public void revealPlayer(Player player) {
        FileConfiguration config = plugin.getSecurityConfig();
        Map<Long, BlockData> cache = sentCache.remove(player.getUniqueId());
        playerStates.remove(player.getUniqueId());

        if (cache != null && !cache.isEmpty()) {
            World world = player.getWorld();
            for (Map.Entry<Long, BlockData> entry : cache.entrySet()) {
                long packed = entry.getKey();
                Block block = world.getBlockAt(unpackX(packed), unpackY(packed), unpackZ(packed));
                player.sendBlockChange(block.getLocation(), block.getBlockData());
            }
        }
    }

    public void onPlayerChunkChange(Player player) {
        if (SecurityUtil.bypasses(plugin, player)) {
            return;
        }
        scheduleRefresh(player, true);
    }

    public void onPlayerMoved(Player player) {
        if (SecurityUtil.bypasses(plugin, player)) {
            return;
        }
        PlayerObfuscationState state = playerStates.computeIfAbsent(
                player.getUniqueId(), ignored -> new PlayerObfuscationState());
        Location loc = player.getLocation();
        if (!state.shouldRefreshPosition(loc, revealDistance(plugin.getSecurityConfig()))) {
            return;
        }
        state.updatePosition(loc);
        scheduleRefresh(player, false);
    }

    private void scheduleRefresh(Player player, boolean fullRing) {
        PlayerObfuscationState state = playerStates.computeIfAbsent(
                player.getUniqueId(), ignored -> new PlayerObfuscationState());
        state.requestRefresh(fullRing);
    }

    private void processApplyQueues() {
        FileConfiguration config = plugin.getSecurityConfig();
        int globalBudget = Math.max(64, config.getInt("anti-xray.max-block-updates-per-tick", 768));
        int used = 0;

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (used >= globalBudget) {
                break;
            }
            if (SecurityUtil.bypasses(plugin, player)) {
                continue;
            }
            PlayerObfuscationState state = playerStates.get(player.getUniqueId());
            if (state == null || !state.hasPendingWork()) {
                continue;
            }
            int playerBudget = Math.min(
                    config.getInt("anti-xray.max-block-updates-per-player", 256),
                    globalBudget - used);
            if (playerBudget <= 0) {
                break;
            }
            used += processPlayerQueue(player, state, playerBudget, config);
        }
    }

    private int processPlayerQueue(Player player, PlayerObfuscationState state, int budget, FileConfiguration config) {
        if (state.isBuilding()) {
            return 0;
        }
        if (!state.beginProcessing()) {
            return 0;
        }

        try {
            if (state.needsChunkRebuild()) {
                state.setBuilding(true);
                buildChunkWork(player, state, config).whenComplete((work, error) -> plugin.getAsyncExecutor().sync(() -> {
                    state.setBuilding(false);
                    if (work != null && !work.isEmpty()) {
                        state.enqueue(work);
                    }
                    state.markChunkRebuildDone();
                }));
                return 0;
            }

            List<Long> batch = state.pollBatch(budget);
            if (batch.isEmpty()) {
                return 0;
            }
            return applyBatch(player, batch, config);
        } finally {
            state.endProcessing();
        }
    }

    private java.util.concurrent.CompletableFuture<List<Long>> buildChunkWork(
            Player player, PlayerObfuscationState state, FileConfiguration config) {
        int radius = chunkRadius(player, config);
        Chunk center = player.getLocation().getChunk();
        World world = player.getWorld();
        List<java.util.concurrent.CompletableFuture<SensitiveChunkCache.ChunkIndex>> futures = new ArrayList<>();

        for (int cx = -radius; cx <= radius; cx++) {
            for (int cz = -radius; cz <= radius; cz++) {
                Chunk chunk = world.getChunkAt(center.getX() + cx, center.getZ() + cz);
                if (!chunk.isLoaded()) {
                    continue;
                }
                futures.add(chunkCache.getOrBuild(chunk, config));
            }
        }

        return java.util.concurrent.CompletableFuture.allOf(futures.toArray(java.util.concurrent.CompletableFuture[]::new))
                .thenApply(ignored -> {
                    List<Long> positions = new ArrayList<>();
                    boolean fullRing = state.consumeFullRingRequest();
                    Set<String> visibleChunks = visibleChunkKeys(player, config);
                    boolean freecamEnabled = config.getBoolean("anti-freecam.enabled", true);
                    boolean xrayEnabled = config.getBoolean("anti-xray.enabled", true);
                    boolean fakeOresEnabled = config.getBoolean("anti-xray.fake-ores.enabled", true);

                    for (int cx = -radius; cx <= radius; cx++) {
                        for (int cz = -radius; cz <= radius; cz++) {
                            Chunk chunk = world.getChunkAt(center.getX() + cx, center.getZ() + cz);
                            if (!chunk.isLoaded()) {
                                continue;
                            }
                            SensitiveChunkCache.ChunkIndex index = chunkCache.getIfPresent(chunk);
                            if (index == null) {
                                continue;
                            }
                            String chunkKey = chunkKey(world.getName(), chunk.getX(), chunk.getZ());
                            boolean chunkVisible = !freecamEnabled || visibleChunks.contains(chunkKey);

                            if (!chunkVisible || fullRing) {
                                addAll(positions, index.sensitive());
                            }
                            if (!chunkVisible || (xrayEnabled && fakeOresEnabled && chunkVisible)) {
                                addAll(positions, index.stone());
                            }
                        }
                    }

                    if (!fullRing) {
                        Location loc = player.getLocation();
                        double revealPad = revealPad(config);
                        double revealPadSq = revealPad * revealPad;
                        positions.removeIf(packed -> {
                            int x = unpackX(packed);
                            int y = unpackY(packed);
                            int z = unpackZ(packed);
                            return distanceSquared(loc.getX(), loc.getY(), loc.getZ(), x + 0.5, y + 0.5, z + 0.5) > revealPadSq;
                        });
                    }
                    return positions;
                });
    }

    private static void addAll(List<Long> target, long[] packedValues) {
        for (long packed : packedValues) {
            target.add(packed);
        }
    }

    private int applyBatch(Player player, List<Long> positions, FileConfiguration config) {
        if (positions.isEmpty()) {
            return 0;
        }

        boolean xrayEnabled = config.getBoolean("anti-xray.enabled", true);
        boolean freecamEnabled = config.getBoolean("anti-freecam.enabled", true);
        boolean fakeOresEnabled = config.getBoolean("anti-xray.fake-ores.enabled", true);
        boolean beyondRevealAlways = config.getBoolean("anti-xray.fake-ores.beyond-reveal-always", true);
        boolean antiSeedcrack = config.getBoolean("anti-seedcrack.enabled", true);
        double revealDistanceSq = Math.pow(revealDistance(config), 2);
        double fakeDensity = config.getDouble("anti-xray.fake-ores.density", 0.07);
        int fakeChance = (int) (fakeDensity * 1000.0);

        Location playerLoc = player.getLocation();
        World world = player.getWorld();
        Set<String> visibleChunks = visibleChunkKeys(player, config);
        Material[] fakeOres = fakeOrePool(config);
        Map<Long, BlockData> cache = sentCache.computeIfAbsent(player.getUniqueId(), ignored -> new ConcurrentHashMap<>());
        int applied = 0;

        for (long packed : positions) {
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);
            Block block = world.getBlockAt(x, y, z);
            Material type = block.getType();
            if (type.isAir()) {
                cache.remove(packed);
                continue;
            }

            boolean sensitive = isSensitive(type, config);
            boolean stoneCandidate = !sensitive && isStoneLike(type);
            boolean chunkVisible = !freecamEnabled || visibleChunks.contains(
                    chunkKey(world.getName(), x >> 4, z >> 4));

            double blockDistSq = distanceSquared(
                    playerLoc.getX(), playerLoc.getY(), playerLoc.getZ(), x + 0.5, y + 0.5, z + 0.5);
            boolean reveal = shouldReveal(
                    blockDistSq, chunkVisible, revealDistanceSq, freecamEnabled, xrayEnabled, sensitive);

            BlockData display;
            if (reveal) {
                display = block.getBlockData();
            } else if (sensitive) {
                display = disguisedBlock(player, block, fakeOres, antiSeedcrack);
            } else if (fakeOresEnabled && stoneCandidate && beyondRevealAlways && blockDistSq > revealDistanceSq) {
                display = fakeOreData(player, x, y, z, fakeOres, antiSeedcrack);
            } else if (fakeOresEnabled && stoneCandidate && fakeChance > 0
                    && Math.floorMod(hash(player, x, y, z, antiSeedcrack), 1000) < fakeChance) {
                display = fakeOreData(player, x, y, z, fakeOres, antiSeedcrack);
            } else {
                continue;
            }

            BlockData previous = cache.get(packed);
            if (display.equals(previous)) {
                continue;
            }
            player.sendBlockChange(block.getLocation(), display);
            if (reveal) {
                cache.remove(packed);
            } else {
                cache.put(packed, display);
            }
            applied++;
        }
        return applied;
    }

    private boolean shouldReveal(double blockDistSq, boolean chunkVisible, double revealDistanceSq,
                                 boolean freecamEnabled, boolean xrayEnabled, boolean sensitive) {
        if (freecamEnabled && !chunkVisible) {
            return false;
        }
        if (sensitive && (xrayEnabled || freecamEnabled)) {
            return blockDistSq <= revealDistanceSq;
        }
        return false;
    }

    private static double revealDistance(FileConfiguration config) {
        return Math.max(0.5, config.getDouble("anti-xray.reveal-distance", 1.0));
    }

    private static double revealPad(FileConfiguration config) {
        double reveal = revealDistance(config);
        double offset = Math.max(0.25, config.getDouble("anti-xray.reveal-pad-offset", 0.75));
        return reveal + offset;
    }

    private Set<String> visibleChunkKeys(Player player, FileConfiguration config) {
        Set<String> visible = new HashSet<>();
        if (!config.getBoolean("anti-freecam.enabled", true)) {
            return visible;
        }
        int visitRadius = Math.max(0, config.getInt("anti-freecam.visit-radius", 0));
        Chunk current = player.getLocation().getChunk();
        String worldName = current.getWorld().getName();
        for (int cx = -visitRadius; cx <= visitRadius; cx++) {
            for (int cz = -visitRadius; cz <= visitRadius; cz++) {
                visible.add(chunkKey(worldName, current.getX() + cx, current.getZ() + cz));
            }
        }
        return visible;
    }

    private BlockData disguisedBlock(Player player, Block block, Material[] fakeOres, boolean antiSeedcrack) {
        Material real = block.getType();
        if (fakeOres.length == 0) {
            return maskStone(block.getWorld(), block.getY());
        }
        int start = Math.floorMod(hash(player, block.getX(), block.getY(), block.getZ(), antiSeedcrack), fakeOres.length);
        for (int offset = 0; offset < fakeOres.length; offset++) {
            Material fake = fakeOres[(start + offset) % fakeOres.length];
            if (fake != real) {
                return fake.createBlockData();
            }
        }
        return maskStone(block.getWorld(), block.getY());
    }

    private BlockData fakeOreData(Player player, int x, int y, int z, Material[] fakeOres, boolean antiSeedcrack) {
        return pickFakeOre(player, x, y, z, fakeOres, antiSeedcrack).createBlockData();
    }

    private Material pickFakeOre(Player player, int x, int y, int z, Material[] fakeOres, boolean antiSeedcrack) {
        if (fakeOres.length == 0) {
            return Material.DEEPSLATE;
        }
        int index = Math.floorMod(hash(player, x, y, z, antiSeedcrack), fakeOres.length);
        return fakeOres[index];
    }

    private int hash(Player player, int x, int y, int z, boolean antiSeedcrack) {
        int seed = serverSalt ^ (x * 7342871) ^ (y * 912367) ^ (z * 438289);
        if (antiSeedcrack) {
            seed ^= player.getUniqueId().hashCode();
        }
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return seed;
    }

    private BlockData maskStone(World world, int y) {
        return switch (world.getEnvironment()) {
            case NETHER -> Material.NETHERRACK.createBlockData();
            case THE_END -> Material.END_STONE.createBlockData();
            default -> (y < 0 ? Material.DEEPSLATE : Material.STONE).createBlockData();
        };
    }

    private boolean isSensitive(Material type, FileConfiguration config) {
        if (type.isAir()) {
            return false;
        }
        if (!config.getBoolean("anti-freecam.sensitive-only", true)) {
            return true;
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

    private boolean isStoneLike(Material type) {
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

    private Material[] fakeOrePool(FileConfiguration config) {
        List<String> configured = config.getStringList("anti-xray.fake-ores.materials");
        if (configured == null || configured.isEmpty()) {
            return DEFAULT_FAKE_ORES;
        }
        Material[] materials = new Material[configured.size()];
        int count = 0;
        for (String name : configured) {
            Material material = Material.matchMaterial(name);
            if (material != null && material.name().endsWith("_ORE")) {
                materials[count++] = material;
            }
        }
        if (count == 0) {
            return DEFAULT_FAKE_ORES;
        }
        if (count == materials.length) {
            return materials;
        }
        Material[] trimmed = new Material[count];
        System.arraycopy(materials, 0, trimmed, 0, count);
        return trimmed;
    }

    private int chunkRadius(Player player, FileConfiguration config) {
        int configured = config.getInt("anti-xray.chunk-radius", -1);
        if (configured >= 0) {
            return configured;
        }
        return Math.min(player.getViewDistance(), 6);
    }

    public void cleanupEntityItemsBatch() {
        if (!plugin.getSecurityConfig().getBoolean("entity-limiter.enabled", true)) {
            return;
        }
        int batchSize = Math.max(8, plugin.getSecurityConfig().getInt("entity-limiter.cleanup-chunks-per-tick", 32));
        int itemLimit = plugin.getSecurityConfig().getInt("entity-limiter.max-items-per-chunk", 24);

        for (World world : plugin.getServer().getWorlds()) {
            Chunk[] chunks = world.getLoadedChunks();
            if (chunks.length == 0) {
                continue;
            }
            int end = Math.min(batchSize, chunks.length);
            for (int i = 0; i < end; i++) {
                int index = (cleanupCursor + i) % chunks.length;
                cleanupChunkItems(chunks[index], itemLimit);
            }
            cleanupCursor = (cleanupCursor + end) % chunks.length;
        }
    }

    private void cleanupChunkItems(Chunk chunk, int itemLimit) {
        int items = 0;
        for (org.bukkit.entity.Entity entity : chunk.getEntities()) {
            if (entity instanceof org.bukkit.entity.Item) {
                items++;
            }
        }
        if (items <= itemLimit) {
            return;
        }
        int target = items - itemLimit;
        int removed = 0;
        for (org.bukkit.entity.Entity entity : chunk.getEntities()) {
            if (entity instanceof org.bukkit.entity.Item) {
                entity.remove();
                removed++;
                if (removed >= target) {
                    break;
                }
            }
        }
    }

    private static String chunkKey(String worldName, int chunkX, int chunkZ) {
        return worldName + ":" + chunkX + "," + chunkZ;
    }

    static long pack(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) z & 0x3FFFFFFL) << 12 | (y & 0xFFFL);
    }

    static int unpackX(long packed) {
        return (int) (packed >> 38);
    }

    static int unpackY(long packed) {
        return (int) (packed & 0xFFFL);
    }

    static int unpackZ(long packed) {
        return (int) ((packed >> 12) & 0x3FFFFFFL);
    }

    private static double distanceSquared(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        double dz = z1 - z2;
        return dx * dx + dy * dy + dz * dz;
    }

    private static final class PlayerObfuscationState {
        private final java.util.ArrayDeque<Long> queue = new java.util.ArrayDeque<>();
        private boolean fullRingRequested = true;
        private boolean chunkRebuildNeeded = true;
        private boolean building;
        private boolean processing;
        private double lastX = Double.NaN;
        private double lastY = Double.NaN;
        private double lastZ = Double.NaN;

        void requestRefresh(boolean fullRing) {
            if (fullRing) {
                fullRingRequested = true;
                chunkRebuildNeeded = true;
            } else {
                chunkRebuildNeeded = true;
            }
        }

        boolean hasPendingWork() {
            return chunkRebuildNeeded || !queue.isEmpty();
        }

        boolean needsChunkRebuild() {
            return chunkRebuildNeeded && queue.isEmpty();
        }

        void markChunkRebuildDone() {
            chunkRebuildNeeded = false;
        }

        boolean consumeFullRingRequest() {
            if (!fullRingRequested) {
                return false;
            }
            fullRingRequested = false;
            return true;
        }

        void enqueue(List<Long> positions) {
            queue.addAll(positions);
        }

        List<Long> pollBatch(int budget) {
            List<Long> batch = new ArrayList<>(Math.min(budget, queue.size()));
            while (batch.size() < budget && !queue.isEmpty()) {
                batch.add(queue.pollFirst());
            }
            return batch;
        }

        boolean beginProcessing() {
            if (processing) {
                return false;
            }
            processing = true;
            return true;
        }

        void endProcessing() {
            processing = false;
        }

        void setBuilding(boolean building) {
            this.building = building;
        }

        boolean isBuilding() {
            return building;
        }

        boolean shouldRefreshPosition(Location loc, double revealDistance) {
            if (Double.isNaN(lastX)) {
                return true;
            }
            double threshold = Math.max(0.35, revealDistance * 0.35);
            return distanceSquared(loc.getX(), loc.getY(), loc.getZ(), lastX, lastY, lastZ) >= threshold * threshold;
        }

        void updatePosition(Location loc) {
            lastX = loc.getX();
            lastY = loc.getY();
            lastZ = loc.getZ();
        }
    }
}
