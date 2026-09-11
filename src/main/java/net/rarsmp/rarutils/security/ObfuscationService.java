package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.guard.GuardService;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ObfuscationService {

    private static final BlockData MASK_STONE = Material.STONE.createBlockData();
    private static final BlockData MASK_DEEPSLATE = Material.DEEPSLATE.createBlockData();
    private static final BlockData MASK_NETHERRACK = Material.NETHERRACK.createBlockData();
    private static final BlockData MASK_END_STONE = Material.END_STONE.createBlockData();
    private static final BlockData MASK_TUFF = Material.TUFF.createBlockData();

    private static final int[][] FACE_OFFSETS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private final RarUtils plugin;
    private SensitiveChunkCache chunkCache;
    /** Packed coords currently sent as stone/deepslate mask for this player. */
    private final Map<UUID, Set<Long>> maskedByPlayer = new ConcurrentHashMap<>();
    /** Packed coords revealed as real ores until the chunk unloads for this player. */
    private final Map<UUID, Set<Long>> revealedByPlayer = new ConcurrentHashMap<>();
    private BukkitTask sweepTask;
    private int cleanupCursor;
    private final Map<UUID, BukkitTask> joinRemaskTasks = new ConcurrentHashMap<>();

    public ObfuscationService(RarUtils plugin) {
        this.plugin = plugin;
    }

    /**
     * Master gate for client-side block masking (sendBlockChange overlays).
     * Anti-freecam alone must never turn it on: the mask/restore packet bursts are what
     * render terrain black. Buried ores and storage are hidden server-side by Paper's
     * anti-xray packet engine, which never touches the client's chunk render state.
     */
    private static boolean blockMaskingEnabled(FileConfiguration config) {
        return config.getBoolean("anti-xray.enabled", false)
                || config.getBoolean("anti-esp.mask-containers", false)
                || config.getBoolean("anti-esp.mask-spawners", false)
                || config.getBoolean("anti-esp.mask-shulkers", false)
                || config.getBoolean("anti-esp.mask-structures", false);
    }

    public void start() {
        stop();
        FileConfiguration config = plugin.getSecurityConfig();
        chunkCache = new SensitiveChunkCache(config.getInt("anti-xray.max-cached-chunks", 2048));
        PaperAntiXrayDisabler.configureIfNeeded(plugin);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            PaperAntiXrayDisabler.configureIfNeeded(plugin);
            remaskOnlinePlayers();
        }, 40L);
        if (!blockMaskingEnabled(config) && !config.getBoolean("anti-freecam.enabled", true)) {
            return;
        }
        int interval = Math.max(20, config.getInt("anti-xray.sweep-interval-ticks", 40));
        sweepTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::sweepAllPlayers, interval, interval);
        AntiFreecamService freecam = plugin.getAntiFreecamService();
        if (freecam != null) {
            freecam.refreshAllOnline();
        }
        remaskOnlinePlayers();
    }

    private void remaskOnlinePlayers() {
        FileConfiguration config = plugin.getSecurityConfig();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!SecurityUtil.bypassesObfuscation(plugin, player)) {
                remaskView(player, config);
            }
        }
    }

    public void stop() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        for (BukkitTask task : joinRemaskTasks.values()) {
            task.cancel();
        }
        joinRemaskTasks.clear();
        maskedByPlayer.clear();
        revealedByPlayer.clear();
        if (chunkCache != null) {
            chunkCache.clear();
        }
    }

    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        BukkitTask task = joinRemaskTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
        maskedByPlayer.remove(uuid);
        revealedByPlayer.remove(uuid);
    }

    public void invalidateChunk(Chunk chunk) {
        if (chunkCache != null) {
            chunkCache.invalidate(chunk);
        }
    }

    public void clearChunkCache() {
        if (chunkCache != null) {
            chunkCache.clear();
        }
    }

    public void onPlayerChunkLoaded(Player player, Chunk chunk) {
        if (shouldSkipObfuscation(player) || chunkCache == null) {
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        if (!blockMaskingEnabled(config)) {
            return;
        }
        if (isAirborne(player)) {
            return;
        }
        if (!chunk.isLoaded()) {
            return;
        }
        if (config.getBoolean("anti-xray.mask-on-chunk-load", true)) {
            chunkCache.getOrBuildSync(chunk, config);
            maskChunkNow(player, chunk, config);
            return;
        }
        requestChunkIndex(chunk, SensitiveChunkCache.key(chunk), config, () -> maskChunkNow(player, chunk, config));
    }

    public void onPlayerChunkUnloaded(Player player, Chunk chunk) {
        restoreChunkMasks(player, chunk);
    }

    public void refreshLoadedChunks(Player player) {
        if (shouldSkipObfuscation(player) || chunkCache == null) {
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        remaskView(player, config);
        UUID uuid = player.getUniqueId();
        BukkitTask existing = joinRemaskTasks.remove(uuid);
        if (existing != null) {
            existing.cancel();
        }
        int delayTicks = Math.max(0, config.getInt("anti-xray.join-remask-delay-ticks", 0));
        int joinRadius = config.getInt("anti-xray.join-remask-chunk-radius", -1);
        int maxRing = joinRadius < 0 ? chunkRadius(player, config) : Math.max(joinRadius, chunkRadius(player, config));
        int chunksPerTick = Math.max(2, config.getInt("anti-xray.join-remask-chunks-per-tick", 8));
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            int ring = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancelJoinRemask(uuid);
                    return;
                }
                if (ring > maxRing) {
                    cancelJoinRemask(uuid);
                    return;
                }
                int processed = remaskRing(player, config, ring, chunksPerTick);
                if (processed <= 0 && ring >= maxRing) {
                    cancelJoinRemask(uuid);
                    return;
                }
                ring++;
            }
        }, delayTicks, 1L);
        joinRemaskTasks.put(uuid, task);
    }

    private void cancelJoinRemask(UUID uuid) {
        BukkitTask task = joinRemaskTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }

    public void revealPlayer(Player player) {
        Set<Long> masked = maskedByPlayer.remove(player.getUniqueId());
        revealedByPlayer.remove(player.getUniqueId());
        if (masked == null || masked.isEmpty()) {
            return;
        }
        World world = player.getWorld();
        for (long packed : masked) {
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);
            Block block = world.getBlockAt(x, y, z);
            player.sendBlockChange(block.getLocation(), block.getBlockData());
        }
    }

    public void onPlayerChunkChange(Player player) {
        if (shouldSkipObfuscation(player) || chunkCache == null) {
            return;
        }
        if (isAirborne(player)) {
            restoreAerialView(player);
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        if (!blockMaskingEnabled(config) || !config.getBoolean("anti-freecam.refresh-on-chunk-change", true)) {
            return;
        }
        remaskRing(player, config, 0, Math.max(2, config.getInt("anti-xray.move-remask-chunks-per-tick", 4)));
    }

    public void onPlayerMoved(Player player) {
        if (chunkCache == null) {
            return;
        }
        if (SecurityUtil.bypassesObfuscation(plugin, player)) {
            return;
        }
        if (isInGuardSpawnZone(player)) {
            revealPlayer(player);
            return;
        }
        if (isAirborne(player)) {
            restoreAerialView(player);
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        if (!blockMaskingEnabled(config)) {
            return;
        }
        restoreSurfaceStructures(player);
        remaskNearby(player, config, 1);
    }

    /** Re-evaluate sensitive blocks around a broken/placed block (uncovers buried ores immediately). */
    public void refreshNearBlock(Player player, Block changed) {
        if (SecurityUtil.bypassesObfuscation(plugin, player) || chunkCache == null || changed == null) {
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        if (!blockMaskingEnabled(config)) {
            return;
        }
        World world = changed.getWorld();
        int cx = changed.getX();
        int cy = changed.getY();
        int cz = changed.getZ();
        boolean xrayEnabled = config.getBoolean("anti-xray.enabled", true);
        boolean espEnabled = config.getBoolean("anti-esp.enabled", true);

        java.util.ArrayList<Long> nearby = new java.util.ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int x = cx + dx;
                    int y = cy + dy;
                    int z = cz + dz;
                    Material type = world.getBlockAt(x, y, z).getType();
                    if (isSensitive(type, config, xrayEnabled, espEnabled)) {
                        nearby.add(pack(x, y, z));
                    }
                }
            }
        }
        if (nearby.isEmpty()) {
            return;
        }
        java.util.HashSet<Long> chunksTouched = new java.util.HashSet<>();
        for (long packed : nearby) {
            chunksTouched.add(((long) chunkOf(packed) << 32) | (chunkZOf(packed) & 0xFFFFFFFFL));
        }
        for (long packedChunk : chunksTouched) {
            Chunk chunk = world.getChunkAt((int) (packedChunk >> 32), (int) packedChunk);
            if (chunk.isLoaded()) {
                invalidateChunk(chunk);
            }
        }
        long[] positions = new long[nearby.size()];
        for (int i = 0; i < nearby.size(); i++) {
            positions[i] = nearby.get(i);
        }
        int budget = config.getInt("anti-xray.max-block-updates-per-player", 512);
        applyBatch(player, positions, config, budget);
    }

    /** Restores stone overlays on terrain below a flying player (fixes black spawn floors from ESP structure masks). */
    public void restoreAerialView(Player player) {
        if (SecurityUtil.bypassesObfuscation(plugin, player)) {
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        Set<Long> masked = maskedByPlayer.get(player.getUniqueId());
        if (masked == null || masked.isEmpty()) {
            return;
        }
        int feetY = player.getLocation().getBlockY();
        int aerialBelow = Math.max(0, config.getInt("anti-esp.aerial-reveal-blocks-below", 24));
        double playerY = player.getLocation().getY();
        World world = player.getWorld();
        Location reusable = new Location(world, 0, 0, 0);
        Iterator<Long> iterator = masked.iterator();
        while (iterator.hasNext()) {
            long packed = iterator.next();
            int y = unpackY(packed);
            if (y <= feetY || playerY - y >= aerialBelow) {
                restorePackedBlock(player, world, packed, reusable);
                iterator.remove();
            }
        }
    }

    /** Clears structure masks on the ground around the player's feet while walking. */
    public void restoreSurfaceStructures(Player player) {
        if (SecurityUtil.bypassesObfuscation(plugin, player)) {
            return;
        }
        Set<Long> masked = maskedByPlayer.get(player.getUniqueId());
        if (masked == null || masked.isEmpty()) {
            return;
        }
        Location playerLoc = player.getLocation();
        int feetY = playerLoc.getBlockY();
        double radius = Math.max(4.0, plugin.getSecurityConfig().getDouble("anti-esp.surface-reveal-horizontal", 12.0));
        World world = player.getWorld();
        Location reusable = new Location(world, 0, 0, 0);
        Iterator<Long> iterator = masked.iterator();
        while (iterator.hasNext()) {
            long packed = iterator.next();
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);
            if (y > feetY + 1) {
                continue;
            }
            if (!isWithinHorizontalDistance(playerLoc.getX(), playerLoc.getZ(), x, z, radius)) {
                continue;
            }
            restorePackedBlock(player, world, packed, reusable);
            iterator.remove();
        }
    }

    /** Drops client-side masks outside the vertical window (fixes black terrain when flying up). */
    public void restoreMasksOutsideVerticalRange(Player player) {
        if (SecurityUtil.bypassesObfuscation(plugin, player)) {
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        int maxVertical = config.getInt("anti-xray.max-mask-vertical-distance", 80);
        if (maxVertical <= 0) {
            return;
        }
        Set<Long> masked = maskedByPlayer.get(player.getUniqueId());
        if (masked == null || masked.isEmpty()) {
            return;
        }
        int playerY = player.getLocation().getBlockY();
        World world = player.getWorld();
        Location reusable = new Location(world, 0, 0, 0);
        Iterator<Long> iterator = masked.iterator();
        while (iterator.hasNext()) {
            long packed = iterator.next();
            int y = unpackY(packed);
            if (Math.abs(playerY - y) <= maxVertical) {
                continue;
            }
            restorePackedBlock(player, world, packed, reusable);
            iterator.remove();
        }
    }

    private void sweepAllPlayers() {
        FileConfiguration config = plugin.getSecurityConfig();
        boolean masking = blockMaskingEnabled(config);
        AntiFreecamService freecam = plugin.getAntiFreecamService();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (masking && !SecurityUtil.bypassesObfuscation(plugin, player)) {
                if (isAirborne(player)) {
                    restoreAerialView(player);
                } else {
                    remaskView(player, config);
                }
            }
            if (freecam != null && !freecam.strictChunkLoadingEnabled()) {
                freecam.ensureNormalRenderDistance(player);
            }
        }
    }

    private void remaskNearby(Player player, FileConfiguration config, int chunkRadius) {
        int budget = config.getInt("anti-xray.max-block-updates-per-player", 256);
        int chunksPerTick = Math.max(1, config.getInt("anti-xray.move-remask-chunks-per-tick", 4));
        int processed = 0;
        outer:
        for (int ring = 0; ring <= chunkRadius; ring++) {
            processed += remaskRing(player, config, ring, chunksPerTick - processed);
            if (processed >= chunksPerTick || budget <= 0) {
                break outer;
            }
        }
    }

    private int remaskRing(Player player, FileConfiguration config, int ring, int chunkBudget) {
        if (chunkBudget <= 0) {
            return 0;
        }
        int budget = config.getInt("anti-xray.max-block-updates-per-player", 256);
        Chunk center = player.getLocation().getChunk();
        World world = player.getWorld();
        int processed = 0;
        if (ring == 0) {
            if (center.isLoaded()) {
                budget = maskChunkNow(player, center, config, budget);
                processed = 1;
            }
            return processed;
        }
        for (int cx = -ring; cx <= ring; cx++) {
            for (int cz = -ring; cz <= ring; cz++) {
                if (Math.abs(cx) != ring && Math.abs(cz) != ring) {
                    continue;
                }
                Chunk chunk = loadedChunk(world, center.getX() + cx, center.getZ() + cz);
                if (chunk == null) {
                    continue;
                }
                budget = maskChunkNow(player, chunk, config, budget);
                processed++;
                if (processed >= chunkBudget || budget <= 0) {
                    return processed;
                }
            }
        }
        return processed;
    }

    private void remaskView(Player player, FileConfiguration config) {
        int radius = chunkRadius(player, config);
        int chunksPerTick = Math.max(1, config.getInt("anti-xray.sweep-chunks-per-tick", 6));
        int processed = 0;
        for (int ring = 0; ring <= radius; ring++) {
            processed += remaskRing(player, config, ring, chunksPerTick - processed);
            if (processed >= chunksPerTick) {
                break;
            }
        }
    }

    private void maskChunkNow(Player player, Chunk chunk, FileConfiguration config) {
        maskChunkNow(player, chunk, config, Integer.MAX_VALUE);
    }

    private int maskChunkNow(Player player, Chunk chunk, FileConfiguration config, int budget) {
        if (!chunk.isLoaded()) {
            return budget;
        }
        SensitiveChunkCache.ChunkIndex index = chunkCache.getIfPresent(chunk);
        if (index == null) {
            index = chunkCache.getOrBuildSync(chunk, config);
        }
        if (index == SensitiveChunkCache.ChunkIndex.EMPTY) {
            return budget;
        }
        return applyBatch(player, index.sensitive(), config, budget);
    }

    private void requestChunkIndex(Chunk chunk, String cacheKey, FileConfiguration config, Runnable whenReady) {
        SensitiveChunkCache.ChunkIndex existing = chunkCache.getIfPresent(chunk);
        if (existing != null) {
            whenReady.run();
            return;
        }
        if (!chunkCache.markBuilding(cacheKey)) {
            plugin.getServer().getScheduler().runTaskLater(plugin, whenReady, 1L);
            return;
        }

        if (!chunk.isLoaded()) {
            chunkCache.finishBuilding(cacheKey, SensitiveChunkCache.ChunkIndex.EMPTY);
            return;
        }

        ChunkSnapshotHolder holder = new ChunkSnapshotHolder(chunk);
        plugin.getAsyncExecutor().supplyAsync(() ->
                SensitiveChunkCache.scanSnapshot(
                        holder.snapshot, holder.baseX, holder.baseZ, holder.worldMin, holder.worldMax, config)
        ).thenAccept(index -> plugin.getAsyncExecutor().sync(() -> {
            chunkCache.finishBuilding(cacheKey, index != null ? index : SensitiveChunkCache.ChunkIndex.EMPTY);
            if (chunk.isLoaded()) {
                whenReady.run();
            }
        }));
    }

    private int applyBatch(Player player, long[] positions, FileConfiguration config, int budget) {
        if (positions.length == 0 || budget <= 0) {
            return budget;
        }
        if (shouldSkipObfuscation(player)) {
            return budget;
        }

        if (!blockMaskingEnabled(config)) {
            return budget;
        }
        boolean xrayEnabled = config.getBoolean("anti-xray.enabled", false);
        boolean espEnabled = config.getBoolean("anti-esp.enabled", true);

        Location playerLoc = player.getLocation();
        World world = player.getWorld();
        Set<Long> masked = maskedByPlayer.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        Set<Long> revealed = revealedByPlayer.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        Location reusable = new Location(world, 0, 0, 0);

        for (long packed : positions) {
            if (budget <= 0) {
                break;
            }
            int x = unpackX(packed);
            int y = unpackY(packed);
            int z = unpackZ(packed);

            Block block = world.getBlockAt(x, y, z);
            Material type = block.getType();
            if (type.isAir()) {
                masked.remove(packed);
                revealed.remove(packed);
                continue;
            }
            if (!isSensitive(type, config, xrayEnabled, espEnabled)) {
                continue;
            }

            String typeName = type.name();
            boolean xrayTarget = isXrayTarget(type, typeName);
            // Exposed-only mode: Paper's packet engine already strips fully-buried ores
            // from chunk data, so client masks cover ONLY air-exposed ores. Never send a
            // restore for a buried ore here — that would leak it past the engine.
            if (xrayTarget && xrayEnabled
                    && config.getBoolean("anti-xray.mask-exposed-only", false)
                    && isBuriedOre(world, x, y, z)) {
                masked.remove(packed);
                revealed.remove(packed);
                continue;
            }
            boolean ultraMode = xrayEnabled && config.getBoolean("anti-xray.ultra-mode", false);
            boolean stickyReveal = xrayTarget && xrayEnabled
                    && config.getBoolean("anti-xray.sticky-reveal-until-chunk-unload", true);
            boolean nearEnough = xrayTarget && xrayEnabled
                    ? isWithinXrayRevealRange(player, x, y, z, config)
                    : isWithinRevealRange(playerLoc, x, y, z, config);
            boolean shouldShowReal = xrayTarget && xrayEnabled
                    ? shouldRevealXrayOre(world, playerLoc, x, y, z, config, ultraMode, nearEnough, stickyReveal, revealed, packed)
                    : nearEnough || (stickyReveal && revealed.contains(packed));
            boolean structureOnly = isStructureTarget(type, typeName, config) && !isEspTarget(type, typeName, config);
            if (!shouldShowReal && structureOnly) {
                if (y <= playerLoc.getBlockY() + 1
                        && isWithinHorizontalDistance(playerLoc.getX(), playerLoc.getZ(), x, z,
                        Math.max(4.0, config.getDouble("anti-esp.surface-reveal-horizontal", 12.0)))) {
                    shouldShowReal = true;
                }
            }
            if (!shouldShowReal && espEnabled && structureOnly) {
                int aerialBelow = Math.max(0, config.getInt("anti-esp.aerial-reveal-blocks-below", 24));
                if (aerialBelow > 0 && playerLoc.getY() - y >= aerialBelow) {
                    shouldShowReal = true;
                }
            }
            boolean wasMasked = masked.contains(packed);

            int maxVertical = config.getInt("anti-xray.max-mask-vertical-distance", 80);
            if (maxVertical > 0 && Math.abs(playerLoc.getY() - y) > maxVertical) {
                if (wasMasked) {
                    reusable.setX(x);
                    reusable.setY(y);
                    reusable.setZ(z);
                    player.sendBlockChange(reusable, block.getBlockData());
                    masked.remove(packed);
                    budget--;
                }
                continue;
            }

            if (shouldShowReal) {
                if (wasMasked) {
                    reusable.setX(x);
                    reusable.setY(y);
                    reusable.setZ(z);
                    player.sendBlockChange(reusable, block.getBlockData());
                    masked.remove(packed);
                    budget--;
                }
                if (stickyReveal) {
                    revealed.add(packed);
                }
            } else if (!wasMasked) {
                reusable.setX(x);
                reusable.setY(y);
                reusable.setZ(z);
                BlockData disguise = ultraMode && xrayTarget
                        ? maskForBuried(block, world, x, y, z)
                        : maskFor(block);
                player.sendBlockChange(reusable, disguise);
                masked.add(packed);
                budget--;
            }
        }
        pruneMaskedIfNeeded(masked, player, world);
        pruneMaskedIfNeeded(revealed);
        return budget;
    }

    private boolean shouldRevealXrayOre(
            World world,
            Location playerLoc,
            int x,
            int y,
            int z,
            FileConfiguration config,
            boolean ultraMode,
            boolean nearEnough,
            boolean stickyReveal,
            Set<Long> revealed,
            long packed
    ) {
        if (!ultraMode) {
            return nearEnough || (stickyReveal && revealed.contains(packed));
        }
        if (config.getBoolean("anti-xray.require-cover", true) && !isBuriedOre(world, x, y, z)) {
            if (stickyReveal) {
                revealed.add(packed);
            }
            return true;
        }
        if (config.getBoolean("anti-xray.hide-below-player", true)
                && y < playerLoc.getBlockY()
                && isWithinHorizontalDistance(
                playerLoc.getX(), playerLoc.getZ(), x, z, config.getDouble("anti-xray.hide-below-horizontal", 4.0))
                && !nearEnough) {
            return false;
        }
        return nearEnough || (stickyReveal && revealed.contains(packed));
    }

    private static boolean isBuriedOre(World world, int x, int y, int z) {
        for (int[] face : FACE_OFFSETS) {
            Material neighbor = world.getBlockAt(x + face[0], y + face[1], z + face[2]).getType();
            if (neighbor.isAir() || isExposedNeighbor(neighbor)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isExposedNeighbor(Material material) {
        if (material.isAir()) {
            return true;
        }
        String name = material.name();
        return material == Material.WATER
                || material == Material.LAVA
                || material == Material.CAVE_AIR
                || material == Material.VOID_AIR
                || name.contains("GLASS")
                || name.contains("LEAVES")
                || name.contains("SAPLING")
                || name.contains("TORCH")
                || name.contains("LANTERN")
                || name.contains("SCAFFOLDING")
                || name.contains("SLAB")
                || name.contains("STAIRS")
                || !material.isOccluding();
    }

    private static boolean isWithinHorizontalDistance(double px, double pz, int bx, int bz, double max) {
        double dx = px - (bx + 0.5);
        double dz = pz - (bz + 0.5);
        return Math.sqrt(dx * dx + dz * dz) <= max;
    }

    private static BlockData maskForBuried(Block block, World world, int x, int y, int z) {
        Material best = null;
        int bestCount = 0;
        Map<Material, Integer> counts = new HashMap<>();
        for (int[] face : FACE_OFFSETS) {
            Material neighbor = world.getBlockAt(x + face[0], y + face[1], z + face[2]).getType();
            if (neighbor.isAir() || isExposedNeighbor(neighbor) || isXrayTarget(neighbor, neighbor.name())) {
                continue;
            }
            int count = counts.merge(neighbor, 1, Integer::sum);
            if (count > bestCount) {
                bestCount = count;
                best = neighbor;
            }
        }
        if (best != null) {
            return best.createBlockData();
        }
        return maskFor(block);
    }

    private boolean isWithinXrayRevealRange(Player player, int bx, int by, int bz, FileConfiguration config) {
        Location playerLoc = player.getLocation();
        if (config.getBoolean("anti-xray.reveal-adjacent-only", false)
                && isFaceAdjacentToPlayer(playerLoc, bx, by, bz)) {
            return true;
        }
        double maxDist = Math.max(0.5, config.getDouble("anti-xray.reveal-distance", 1.5));
        Location eye = player.getEyeLocation();
        if (distanceToBlock(eye.getX(), eye.getY(), eye.getZ(), bx, by, bz) <= maxDist) {
            return true;
        }
        double px = playerLoc.getX();
        double py = playerLoc.getY();
        double pz = playerLoc.getZ();
        return distanceToBlock(px, py, pz, bx, by, bz) <= maxDist
                || distanceToBlock(px, py + 1.0, pz, bx, by, bz) <= maxDist;
    }

    /** Drops stale entries if a player's set grows too large (view-distance drift). */
    private void pruneMaskedIfNeeded(Set<Long> masked) {
        pruneMaskedIfNeeded(masked, null, null);
    }

    private void pruneMaskedIfNeeded(Set<Long> masked, Player player, World world) {
        int limit = plugin.getSecurityConfig().getInt("anti-xray.max-masked-blocks-per-player", 32768);
        if (masked.size() <= limit) {
            return;
        }
        Iterator<Long> iterator = masked.iterator();
        int remove = masked.size() - limit;
        Location reusable = player != null && world != null ? new Location(world, 0, 0, 0) : null;
        while (remove > 0 && iterator.hasNext()) {
            long packed = iterator.next();
            if (player != null && world != null) {
                restorePackedBlock(player, world, packed, reusable);
            }
            iterator.remove();
            remove--;
        }
    }

    private void restoreChunkMasks(Player player, Chunk chunk) {
        UUID uuid = player.getUniqueId();
        Set<Long> masked = maskedByPlayer.get(uuid);
        if (masked != null && !masked.isEmpty()) {
            int chunkX = chunk.getX();
            int chunkZ = chunk.getZ();
            // Client dropped this chunk — only clear tracking; block-change packets here cause black void.
            masked.removeIf(packed -> chunkOf(packed) == chunkX && chunkZOf(packed) == chunkZ);
        }
        clearRevealedInChunk(uuid, chunk);
    }

    private void clearRevealedInChunk(UUID uuid, Chunk chunk) {
        Set<Long> revealed = revealedByPlayer.get(uuid);
        if (revealed == null || revealed.isEmpty()) {
            return;
        }
        int chunkX = chunk.getX();
        int chunkZ = chunk.getZ();
        revealed.removeIf(packed -> chunkOf(packed) == chunkX && chunkZOf(packed) == chunkZ);
    }

    private void restorePackedBlock(Player player, World world, long packed, Location reusable) {
        int x = unpackX(packed);
        int y = unpackY(packed);
        int z = unpackZ(packed);
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return;
        }
        Block block = world.getBlockAt(x, y, z);
        // In exposed-only mode a masked ore that has since been covered is handled by
        // Paper's packet engine — restoring the real block here would leak it.
        if (isXrayTarget(block.getType(), block.getType().name())
                && plugin.getSecurityConfig().getBoolean("anti-xray.mask-exposed-only", false)
                && isBuriedOre(world, x, y, z)) {
            return;
        }
        reusable.setX(x);
        reusable.setY(y);
        reusable.setZ(z);
        player.sendBlockChange(reusable, block.getBlockData());
    }

    private boolean isWithinRevealRange(Location playerLoc, int bx, int by, int bz, FileConfiguration config) {
        boolean adjacentOnly = config.getBoolean("anti-esp.reveal-adjacent-only", true);
        if (adjacentOnly) {
            return isFaceAdjacentToPlayer(playerLoc, bx, by, bz);
        }
        double maxDist = Math.max(0.5, config.getDouble("anti-esp.reveal-distance", 1.0));
        double px = playerLoc.getX();
        double py = playerLoc.getY();
        double pz = playerLoc.getZ();
        return distanceToBlock(px, py, pz, bx, by, bz) <= maxDist
                || distanceToBlock(px, py + 1.0, pz, bx, by, bz) <= maxDist;
    }

    private static boolean isFaceAdjacentToPlayer(Location playerLoc, int bx, int by, int bz) {
        int feetX = playerLoc.getBlockX();
        int feetY = playerLoc.getBlockY();
        int feetZ = playerLoc.getBlockZ();
        if (isFaceAdjacent(feetX, feetY, feetZ, bx, by, bz)) {
            return true;
        }
        return isFaceAdjacent(feetX, feetY + 1, feetZ, bx, by, bz);
    }

    private static boolean isFaceAdjacent(int px, int py, int pz, int bx, int by, int bz) {
        return Math.abs(px - bx) + Math.abs(py - by) + Math.abs(pz - bz) == 1;
    }

    private static double distanceToBlock(double px, double py, double pz, int bx, int by, int bz) {
        double nearestX = clamp(px, bx, bx + 1.0);
        double nearestY = clamp(py, by, by + 1.0);
        double nearestZ = clamp(pz, bz, bz + 1.0);
        double dx = px - nearestX;
        double dy = py - nearestY;
        double dz = pz - nearestZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static BlockData maskFor(Block block) {
        Material type = block.getType();
        String name = type.name();
        return switch (block.getWorld().getEnvironment()) {
            case NETHER -> MASK_NETHERRACK;
            case THE_END -> MASK_END_STONE;
            default -> {
                if (name.startsWith("DEEPSLATE_") || block.getY() < 0) {
                    yield MASK_DEEPSLATE;
                }
                if (name.contains("TUFF") || type == Material.RAW_IRON_BLOCK || type == Material.RAW_COPPER_BLOCK
                        || type == Material.RAW_GOLD_BLOCK) {
                    yield MASK_TUFF;
                }
                yield MASK_STONE;
            }
        };
    }

    /**
     * A block is only ever masked because anti-xray or an anti-esp mask category asked for it.
     * Anti-freecam must not widen this: it used to mark every ore sensitive on its own, so
     * turning anti-xray off silently switched ores to face-adjacent-only reveal and blacked out
     * terrain instead of disabling masking.
     */
    private boolean isSensitive(Material type, FileConfiguration config, boolean xrayEnabled, boolean espEnabled) {
        if (type.isAir() || !blockMaskingEnabled(config)) {
            return false;
        }
        String name = type.name();
        if (xrayEnabled && isXrayTarget(type, name)) {
            return true;
        }
        if (espEnabled && isEspTarget(type, name, config)) {
            return true;
        }
        return espEnabled && isStructureTarget(type, name, config);
    }

    private static boolean isXrayTarget(Material type, String name) {
        if (isAmethyst(type, name)) {
            return false;
        }
        return name.endsWith("_ORE")
                || name.contains("RAW_")
                || type == Material.ANCIENT_DEBRIS;
    }

    private static boolean isAmethyst(Material type, String name) {
        return name.contains("AMETHYST");
    }

    private static boolean isEspTarget(Material type, String name, FileConfiguration config) {
        if (config.getBoolean("anti-esp.mask-containers", true) && isStorageBlock(type, name)) {
            return true;
        }
        if (config.getBoolean("anti-esp.mask-spawners", true) && type == Material.SPAWNER) {
            return true;
        }
        return config.getBoolean("anti-esp.mask-shulkers", true) && name.contains("SHULKER_BOX");
    }

    private static boolean isStorageBlock(Material type, String name) {
        return type == Material.CHEST
                || type == Material.TRAPPED_CHEST
                || type == Material.BARREL
                || type == Material.ENDER_CHEST
                || type == Material.DISPENSER
                || type == Material.DROPPER
                || type == Material.HOPPER
                || type == Material.FURNACE
                || type == Material.BLAST_FURNACE
                || type == Material.SMOKER
                || type == Material.BREWING_STAND
                || type == Material.CRAFTER
                || type == Material.LECTERN
                || type == Material.DECORATED_POT
                || name.endsWith("_CHEST");
    }

    private static boolean isAirborne(Player player) {
        if (player.isFlying() || player.isGliding()) {
            return true;
        }
        // Jumping, falling, or guard double-jump — avoid stone overlays on terrain below.
        return !player.isOnGround();
    }

    private static boolean isStructureTarget(Material type, String name, FileConfiguration config) {
        if (!config.getBoolean("anti-esp.mask-structures", true)) {
            return false;
        }
        return type == Material.RAIL
                || type == Material.POWERED_RAIL
                || type == Material.DETECTOR_RAIL
                || type == Material.ACTIVATOR_RAIL
                || type == Material.COBWEB
                || type == Material.MOSSY_COBBLESTONE
                || type == Material.LADDER
                || name.contains("CHAIN")
                || type == Material.IRON_BARS
                || type == Material.TORCH
                || type == Material.WALL_TORCH
                || type == Material.SOUL_TORCH
                || type == Material.SOUL_WALL_TORCH
                || type == Material.REDSTONE_TORCH
                || type == Material.REDSTONE_WALL_TORCH
                || type == Material.TRIAL_SPAWNER
                || type == Material.VAULT
                || name.contains("INFESTED")
                || name.contains("DUNGEON")
                || name.contains("MOSSY")
                || name.contains("CRACKED_STONE")
                || name.contains("CHISELED");
    }

    private boolean isSensitive(Material type, FileConfiguration config) {
        return isSensitive(type, config,
                config.getBoolean("anti-xray.enabled", true),
                config.getBoolean("anti-esp.enabled", true));
    }

    private static Chunk loadedChunk(World world, int chunkX, int chunkZ) {
        if (!world.isChunkLoaded(chunkX, chunkZ)) {
            return null;
        }
        return world.getChunkAt(chunkX, chunkZ);
    }

    private boolean isInGuardSpawnZone(Player player) {
        if (!plugin.getSecurityConfig().getBoolean("anti-esp.skip-guard-zones", true)) {
            return false;
        }
        GuardService guard = plugin.getGuardService();
        return guard != null && guard.safeZoneAtHorizontally(player.getLocation()) != null;
    }

    public boolean isPlayerAerial(Player player) {
        return isAirborne(player);
    }

    private boolean shouldSkipObfuscation(Player player) {
        return SecurityUtil.bypassesObfuscation(plugin, player) || isInGuardSpawnZone(player);
    }

    private int chunkRadius(Player player, FileConfiguration config) {
        if (config.getBoolean("anti-freecam.enabled", true)
                && config.getBoolean("anti-freecam.strict-chunk-loading", false)) {
            int freecamRadius = config.contains("anti-freecam.chunk-load-radius")
                    ? config.getInt("anti-freecam.chunk-load-radius")
                    : config.getInt("anti-freecam.visit-radius", -1);
            if (freecamRadius < 0) {
                return Math.max(2, Bukkit.getViewDistance());
            }
            return Math.max(freecamRadius, Math.max(2, Bukkit.getViewDistance()));
        }
        int serverView = Math.max(2, Bukkit.getViewDistance());
        int configured = config.getInt("anti-xray.chunk-radius", 6);
        if (configured < 0) {
            configured = 6;
        }
        return Math.max(2, Math.min(configured, serverView));
    }

    private static int chunkOf(long packed) {
        return unpackX(packed) >> 4;
    }

    private static int chunkZOf(long packed) {
        return unpackZ(packed) >> 4;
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

    static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    static int unpackX(long packed) {
        int x = (int) ((packed >> 38) & 0x3FFFFFF);
        return signExtend(x, 26);
    }

    static int unpackY(long packed) {
        int y = (int) (packed & 0xFFF);
        return signExtend(y, 12);
    }

    static int unpackZ(long packed) {
        int z = (int) ((packed >> 12) & 0x3FFFFFF);
        return signExtend(z, 26);
    }

    private static int signExtend(int value, int bits) {
        int shift = 32 - bits;
        return (value << shift) >> shift;
    }

    /** Snapshot must be captured on the main thread before async scan. */
    private static final class ChunkSnapshotHolder {
        final org.bukkit.ChunkSnapshot snapshot;
        final int baseX;
        final int baseZ;
        final int worldMin;
        final int worldMax;

        ChunkSnapshotHolder(Chunk chunk) {
            World world = chunk.getWorld();
            this.snapshot = chunk.getChunkSnapshot(true, false, false);
            this.baseX = chunk.getX() << 4;
            this.baseZ = chunk.getZ() << 4;
            this.worldMin = world.getMinHeight();
            this.worldMax = world.getMaxHeight() - 1;
        }
    }
}
