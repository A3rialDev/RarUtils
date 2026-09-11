package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.service.RtpTeleportService;
import net.rarsmp.rarutils.util.DevSettingsUtil;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

public final class CrossServerRtpService {

    private static final long DIRECT_SPAWN_GRACE_MS = 60_000L;

    private static final long PREWARM_TTL_MS = 30_000L;

    private record Prewarm(String target, long atMillis) {
    }

    private final RarUtils plugin;
    private final CrossServerRtpStore store;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();
    private final Map<UUID, Prewarm> prewarmed = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<UUID, CrossServerRtpStore.ReadyResponse> earlyReady = new java.util.concurrent.ConcurrentHashMap<>();
    // Read from the async spawn-location event, written on the main thread.
    private final Map<UUID, PreparedSpawn> preparedSpawns = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<UUID, DirectSpawn> recentDirectSpawns = new java.util.concurrent.ConcurrentHashMap<>();

    public CrossServerRtpService(RarUtils plugin) {
        this.plugin = plugin;
        this.store = new CrossServerRtpStore(plugin);
    }

    public void start() {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null || !store.isAvailable()) {
            return;
        }
        String serverId = crossServer.currentServerName();
        if (serverId == null || serverId.isBlank()) {
            return;
        }
        store.subscribeArrivals(serverId, uuid -> Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                handleJoin(player);
            }
        }));
        store.subscribePrepare(serverId, request ->
                Bukkit.getScheduler().runTask(plugin, () -> prepareSpawn(request)));
        store.subscribeReady(serverId, response ->
                Bukkit.getScheduler().runTask(plugin, () -> handleReadyResponse(response)));
        store.subscribeCancelPrepare(serverId, uuid ->
                Bukkit.getScheduler().runTask(plugin, () -> releasePrepared(uuid)));
    }

    public void shutdown() {
        boolean restarting = plugin.getCrossServerLimboService() != null
                && plugin.getCrossServerLimboService().isRestarting();
        for (ActiveTeleport active : activeTeleports.values()) {
            active.cancelTasks();
            if (restarting) {
                Player player = Bukkit.getPlayer(active.playerId);
                if (player != null && player.isOnline()) {
                    SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
                }
            }
        }
        activeTeleports.clear();
        for (UUID uuid : new ArrayList<>(preparedSpawns.keySet())) {
            releasePrepared(uuid);
        }
        recentDirectSpawns.clear();
    }

    public boolean hasPending(UUID playerUuid) {
        return preparedSpawns.containsKey(playerUuid) || store.peek(playerUuid) != null;
    }

    public boolean isAvailable() {
        return store.isAvailable()
                && plugin.getDatabaseService().isCrossServerEnabled()
                && plugin.getCrossServerService() != null
                && plugin.getCrossServerService().isCrossServerConfigured();
    }

    public void startCrossServerRtp(Player player, RtpRegionSettings region, String regionKey) {
        FileConfiguration config = plugin.getRtpConfig();
        if (!isAvailable()) {
            player.sendMessage("Cross-server RTP requires Redis. Check database.yml redis settings.");
            return;
        }
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (plugin.getRtpCooldownService().isOnCooldown(player)) {
            int remaining = plugin.getRtpCooldownService().getRemainingSeconds(player);
            MessageUtil.sendFeature(player, config, "cooldown", "{seconds}", String.valueOf(remaining));
            return;
        }
        if (!region.isServerRtp()) {
            player.sendMessage("This region is not configured for cross-server RTP.");
            return;
        }

        Location startLoc = player.getLocation().clone();
        int countdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
        String regionDisplay = region.getDisplayName(regionKey);
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds,
                region, regionKey != null ? regionKey : "", regionDisplay);
        activeTeleports.put(player.getUniqueId(), active);

        // A prewarm from opening the GUI may already have a confirmed spot —
        // then the countdown is the only wait left.
        CrossServerRtpStore.ReadyResponse early = earlyReady.remove(player.getUniqueId());
        Prewarm warm = prewarmed.get(player.getUniqueId());
        boolean warmMatches = warm != null
                && warm.target().equalsIgnoreCase(region.getCrossServerTarget())
                && System.currentTimeMillis() - warm.atMillis() < PREWARM_TTL_MS;
        if (early != null && early.ok() && warmMatches) {
            active.ready = true;
            active.readyX = early.x();
            active.readyZ = early.z();
        } else if (!warmMatches) {
            // Ask the destination to resolve a safe spot and preload its chunks
            // while the countdown runs, so the transfer itself is instant.
            store.publishPrepare(new CrossServerRtpPrepare(
                    player.getUniqueId(),
                    plugin.getCrossServerService().currentServerName(),
                    region.getCrossServerTarget(),
                    region.getWorldName(),
                    region.getRadius(),
                    active.regionKey,
                    regionDisplay,
                    System.currentTimeMillis()));
        }
        // else: prewarm in flight for this target — its ready response will be
        // routed to this active teleport by handleReadyResponse.

        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            Bukkit.getScheduler().runTask(plugin, () -> onCountdownComplete(active));
            return;
        }

        active.beginCountdown(() -> onCountdownComplete(active));
    }

    /**
     * Called when the player opens the region GUI: the destination starts
     * resolving and pinning a spot before they even click, so the click only
     * has to wait out the countdown.
     */
    public void prewarm(Player player, RtpRegionSettings region) {
        if (!isAvailable() || !region.isServerRtp()) {
            return;
        }
        String target = region.getCrossServerTarget();
        String self = plugin.getCrossServerService().currentServerName();
        if (self != null && self.equalsIgnoreCase(target)) {
            return;
        }
        Prewarm last = prewarmed.get(player.getUniqueId());
        if (last != null && last.target().equalsIgnoreCase(target)
                && System.currentTimeMillis() - last.atMillis() < PREWARM_TTL_MS) {
            return;
        }
        prewarmed.put(player.getUniqueId(), new Prewarm(target, System.currentTimeMillis()));
        earlyReady.remove(player.getUniqueId());
        store.publishPrepare(new CrossServerRtpPrepare(
                player.getUniqueId(),
                self,
                target,
                region.getWorldName(),
                region.getRadius(),
                "",
                region.getDisplayName(target),
                System.currentTimeMillis()));
    }

    private void onCountdownComplete(ActiveTeleport active) {
        Player player = Bukkit.getPlayer(active.playerId);
        if (player == null || !player.isOnline()) {
            activeTeleports.remove(active.playerId);
            return;
        }
        if (active.ready) {
            transferNow(player, active);
            return;
        }
        RtpTeleportService rtp = plugin.getRtpTeleportService();
        if (rtp != null) {
            rtp.scheduleSlowRtpExcuse(active.playerId, () -> 1);
        }
        // Destination has not confirmed yet — give it a moment, then transfer
        // anyway and let the after-join fallback handle placement.
        long timeoutMs = Math.max(0L, plugin.getRtpConfig().getLong("cross-server.prepare-timeout-ms", 3000L));
        if (timeoutMs == 0L) {
            transferNow(player, active);
            return;
        }
        active.awaiting = true;
        active.waitTaskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            active.waitTaskId = -1;
            Player online = Bukkit.getPlayer(active.playerId);
            if (online == null || !online.isOnline()) {
                activeTeleports.remove(active.playerId);
                return;
            }
            transferNow(online, active);
        }, Math.max(1L, timeoutMs / 50L)).getTaskId();
    }

    private void handleReadyResponse(CrossServerRtpStore.ReadyResponse response) {
        ActiveTeleport active = activeTeleports.get(response.playerUuid());
        if (active == null) {
            // Prewarm response arriving before the player clicked — keep it for
            // when the actual teleport starts.
            if (response.ok()) {
                earlyReady.put(response.playerUuid(), response);
            }
            return;
        }
        Player player = Bukkit.getPlayer(response.playerUuid());
        if (player == null || !player.isOnline()) {
            active.cancelTasks();
            activeTeleports.remove(response.playerUuid());
            return;
        }
        if (!response.ok()) {
            active.cancelTasks();
            activeTeleports.remove(response.playerUuid());
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return;
        }
        active.ready = true;
        active.readyX = response.x();
        active.readyZ = response.z();
        if (active.awaiting) {
            transferNow(player, active);
        }
    }

    private void transferNow(Player player, ActiveTeleport active) {
        active.cancelTasks();
        activeTeleports.remove(active.playerId);
        RtpTeleportService rtp = plugin.getRtpTeleportService();
        if (rtp != null) {
            rtp.clearSlowRtpExcuse(active.playerId);
        }

        CoordinatePick coordinates = active.ready
                ? new CoordinatePick(active.readyX, active.readyZ)
                : active.pickCoordinates();
        CrossServerRtpPending pending = new CrossServerRtpPending(
                active.playerId,
                active.region.getCrossServerTarget(),
                active.region.getWorldName(),
                coordinates.x(),
                coordinates.z(),
                active.regionKey,
                active.regionDisplay,
                System.currentTimeMillis());
        store.save(pending);

        FileConfiguration config = plugin.getRtpConfig();
        // Blank message = transfer silently, straight from the countdown.
        String body = config.getString("messages.transferring.message", "");
        if (body != null && !body.isBlank()) {
            String prefix = config.getString("prefix", "&#22ff5f&lRTP &#888888▶");
            MessageUtil.sendPrefixed(player, prefix, body.replace("{region}", active.regionDisplay), MessageDelivery.BOTH);
        }

        plugin.getCrossServerService().connectPlayer(player, active.region.getCrossServerProxyTarget());
    }

    /**
     * Destination side: resolve a safe location and pin its chunks before the
     * player arrives, so they can spawn directly at the RTP spot.
     */
    private void prepareSpawn(CrossServerRtpPrepare request) {
        World world = Bukkit.getWorld(request.worldName());
        if (world == null) {
            store.publishReady(request.originServer(), request.playerUuid(), false, 0, 0);
            return;
        }
        int maxTries = Math.max(1, plugin.getRtpConfig().getInt("teleport.max-tries", 40));
        int radius = Math.max(100, request.radius());
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<CoordinatePick> attempts = new ArrayList<>(maxTries);
        for (int i = 0; i < maxTries; i++) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double distance = random.nextDouble(Math.max(50, radius * 0.2), radius);
            attempts.add(new CoordinatePick(
                    (int) Math.round(Math.cos(angle) * distance),
                    (int) Math.round(Math.sin(angle) * distance)));
        }
        tryPrepareBatch(request, world, attempts, 0);
    }

    private static final int PREPARE_BATCH_SIZE = 16;

    /**
     * Loads candidate chunks in parallel batches instead of one at a time so the
     * "ready" confirmation almost always beats the origin's countdown — that is
     * what keeps the arrival on the instant direct-spawn path.
     */
    private void tryPrepareBatch(CrossServerRtpPrepare request, World world,
                                 List<CoordinatePick> attempts, int start) {
        if (start >= attempts.size()) {
            store.publishReady(request.originServer(), request.playerUuid(), false, 0, 0);
            return;
        }
        int end = Math.min(attempts.size(), start + PREPARE_BATCH_SIZE);
        List<CompletableFuture<?>> loads = new ArrayList<>(end - start);
        for (int i = start; i < end; i++) {
            CoordinatePick pick = attempts.get(i);
            // Urgent: jump the chunk scheduler queue — the countdown is racing us.
            loads.add(world.getChunkAtAsync(pick.x() >> 4, pick.z() >> 4, true, true)
                    .exceptionally(error -> null));
        }
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new))
                .whenComplete((v, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    for (int i = start; i < end; i++) {
                        CoordinatePick pick = attempts.get(i);
                        Location safe = findSafeLocation(world, pick.x(), pick.z());
                        if (safe != null) {
                            pinAndConfirm(request, world, safe);
                            return;
                        }
                    }
                    tryPrepareBatch(request, world, attempts, end);
                }));
    }

    private void pinAndConfirm(CrossServerRtpPrepare request, World world, Location location) {
        // Confirm ready the moment the landing chunk itself is pinned — the
        // surrounding area keeps loading in the background. Waiting for the
        // whole preload area to generate could outlast the countdown and push
        // the player into the slow after-join fallback.
        releasePrepared(request.playerUuid());
        int chunkX = location.getBlockX() >> 4;
        int chunkZ = location.getBlockZ() >> 4;
        List<int[]> ticketed = new ArrayList<>();
        world.addPluginChunkTicket(chunkX, chunkZ, plugin);
        ticketed.add(new int[]{chunkX, chunkZ});

        long expirySeconds = Math.max(5L,
                plugin.getRtpConfig().getLong("cross-server.prepared-expiry-seconds", 60L));
        int expiryTaskId = Bukkit.getScheduler().runTaskLater(plugin,
                () -> releasePrepared(request.playerUuid()), expirySeconds * 20L).getTaskId();
        PreparedSpawn prepared = new PreparedSpawn(location, world.getName(), ticketed, expiryTaskId);
        preparedSpawns.put(request.playerUuid(), prepared);
        store.publishReady(request.originServer(), request.playerUuid(), true,
                location.getBlockX(), location.getBlockZ());

        int radius = Math.max(0, plugin.getRtpConfig().getInt("cross-server.preload-radius-chunks", 5));
        List<int[]> ring = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx != 0 || dz != 0) {
                    ring.add(new int[]{dx, dz});
                }
            }
        }
        // Closest chunks first — they are the ones the client needs to dismiss
        // "Loading Terrain", the outer ring can trickle in afterwards.
        ring.sort(java.util.Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        for (int[] offset : ring) {
            int cx = chunkX + offset[0];
            int cz = chunkZ + offset[1];
            world.getChunkAtAsync(cx, cz, true).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                // Only pin while this prepared spawn is still the active one.
                if (preparedSpawns.get(request.playerUuid()) == prepared) {
                    world.addPluginChunkTicket(cx, cz, plugin);
                    ticketed.add(new int[]{cx, cz});
                }
            }));
        }
    }

    /**
     * Called from PlayerSpawnLocationEvent so the player logs in directly at the
     * prepared RTP location instead of spawning first and teleporting after.
     */
    public Location consumePreparedSpawn(UUID playerUuid) {
        PreparedSpawn prepared = preparedSpawns.remove(playerUuid);
        if (prepared == null) {
            return null;
        }
        if (prepared.expiryTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(prepared.expiryTaskId());
        }
        long now = System.currentTimeMillis();
        recentDirectSpawns.entrySet().removeIf(entry -> now - entry.getValue().atMillis() > DIRECT_SPAWN_GRACE_MS);
        recentDirectSpawns.put(playerUuid, new DirectSpawn(prepared.location().clone(), now));
        // Keep the area pinned briefly while the client streams it in.
        Bukkit.getScheduler().runTaskLater(plugin, () -> releaseTickets(prepared), 200L);
        // The redis fallback record is no longer needed.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> store.take(playerUuid));

        Location spawn = prepared.location().clone();
        if (plugin.getRtpConfig().getBoolean("cross-server.sky-join", true) && spawn.getWorld() != null) {
            // The client dismisses "Loading Terrain" instantly when the join
            // position is outside the build height — no chunk render needed.
            // Spawn high over the RTP spot (same chunk, so the right chunks
            // stream immediately), then handleJoin drops the player down with a
            // same-dimension teleport, which never shows a loading screen.
            spawn.setY(spawn.getWorld().getMaxHeight() + 200);
        }
        return spawn;
    }

    public void handleJoin(Player player) {
        UUID uuid = player.getUniqueId();
        DirectSpawn direct = recentDirectSpawns.remove(uuid);
        if (direct != null && System.currentTimeMillis() - direct.atMillis() < DIRECT_SPAWN_GRACE_MS) {
            finishDirectArrival(player, direct.location());
            return;
        }
        // The spawn-location hook can be missed (another plugin overriding the
        // spawn, event not firing) — if a prepared spot still exists, use it.
        Location prepared = consumePreparedSpawn(uuid);
        if (prepared != null) {
            recentDirectSpawns.remove(uuid);
            squeezeViewDistance(player);
            player.teleportAsync(prepared).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    applyArrivalSuccess(player);
                    plugin.getLogger().info("Cross-server RTP: prepared spot applied after join for " + player.getName());
                }
            }));
            return;
        }
        if (!store.isAvailable()) {
            return;
        }
        takePendingWithRetry(player, 0);
    }

    /**
     * The pending record is written by the origin server right before the proxy
     * switch; under load it can land in Redis after the player already joined
     * here, so poll briefly instead of giving up on the first miss. Staleness
     * is bounded by the record's Redis TTL — never by comparing wall clocks of
     * two different machines, which is what used to skip valid arrivals.
     */
    private void takePendingWithRetry(Player player, int attempt) {
        if (!player.isOnline()) {
            return;
        }
        CrossServerRtpPending pending = store.take(player.getUniqueId());
        if (pending != null) {
            processArrival(player, pending);
            return;
        }
        if (attempt >= 8) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> takePendingWithRetry(player, attempt + 1), 10L);
    }

    private void finishDirectArrival(Player player, Location target) {
        squeezeViewDistance(player);
        plugin.getLogger().info("Cross-server RTP: direct spawn used for " + player.getName());
        if (target == null || target.getWorld() == null) {
            applyArrivalSuccess(player);
            return;
        }
        boolean skyJoin = player.getLocation().getY() > target.getWorld().getMaxHeight();
        if (skyJoin) {
            // The player logged in above the build height so the client closed
            // "Loading Terrain" on its very first frame. Freeze them for a few
            // ticks while the landing chunks (same x/z, already pinned) stream
            // in, then drop them — a same-dimension teleport never shows a
            // loading screen.
            player.setGravity(false);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                player.teleportAsync(target).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    player.setGravity(true);
                    player.setFallDistance(0.0f);
                    applyArrivalSuccess(player);
                }));
            }, 2L);
            return;
        }
        applyArrivalSuccess(player);
        // Verify a tick later that nothing (session restore, other join hooks)
        // overrode the spawn location; if it did, snap back to the RTP spot.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            boolean sameWorld = player.getWorld().getName().equals(target.getWorld().getName());
            if (!sameWorld || player.getLocation().distanceSquared(target) > 9.0) {
                player.teleportAsync(target);
                plugin.getLogger().info("Cross-server RTP: spawn was overridden, re-teleported " + player.getName());
            }
        });
    }

    private void applyArrivalSuccess(Player player) {
        RtpTeleportService rtp = plugin.getRtpTeleportService();
        if (rtp != null) {
            rtp.finishRtpArrival(player);
            return;
        }
        plugin.getRtpCooldownService().applyCooldown(player);
        MessageUtil.sendFeature(player, plugin.getRtpConfig(), "success");
        SoundUtil.play(player, plugin.getRtpConfig(), "teleport-success");
    }

    private void processArrival(Player player, CrossServerRtpPending pending) {
        World world = Bukkit.getWorld(pending.worldName());
        if (world == null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return;
        }
        boolean hide = plugin.getRtpConfig().getBoolean("cross-server.hide-during-teleport", true);
        if (hide) {
            player.setInvisible(true);
        }

        // Fallback path: only wait for the landing chunk so the teleport fires
        // as soon as possible; the surrounding area streams in afterwards.
        int chunkX = pending.x() >> 4;
        int chunkZ = pending.z() >> 4;
        world.getChunkAtAsync(chunkX, chunkZ, true, true).whenComplete((chunk, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (hide) {
                        player.setInvisible(false);
                    }
                    Location location = findSafeLocation(world, pending.x(), pending.z());
                    if (location == null) {
                        MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
                        return;
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx != 0 || dz != 0) {
                                world.getChunkAtAsync(chunkX + dx, chunkZ + dz, true);
                            }
                        }
                    }
                    squeezeViewDistance(player);
                    player.teleportAsync(location).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) {
                            return;
                        }
                        applyArrivalSuccess(player);
                        plugin.getLogger().info("Cross-server RTP: after-join fallback used for " + player.getName());
                    }));
                }));
    }

    private void squeezeViewDistance(Player player) {
        net.rarsmp.rarutils.util.FastArrival.squeeze(plugin, player);
    }

    private void releasePrepared(UUID playerUuid) {
        PreparedSpawn prepared = preparedSpawns.remove(playerUuid);
        if (prepared == null) {
            return;
        }
        if (prepared.expiryTaskId() != -1) {
            Bukkit.getScheduler().cancelTask(prepared.expiryTaskId());
        }
        releaseTickets(prepared);
    }

    private void releaseTickets(PreparedSpawn prepared) {
        World world = Bukkit.getWorld(prepared.worldName());
        if (world == null) {
            return;
        }
        for (int[] chunk : prepared.ticketedChunks()) {
            world.removePluginChunkTicket(chunk[0], chunk[1], plugin);
        }
    }

    private Location findSafeLocation(World world, int x, int z) {
        if (net.rarsmp.rarutils.util.SafeRtpRules.isWaterColumn(world, x, z)) {
            return null;
        }
        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight() || net.rarsmp.rarutils.util.SafeRtpRules.isAboveNetherRoof(world, y + 1)) {
            return null;
        }
        Location candidate = new Location(world, x + 0.5, y + 1, z + 0.5);
        return isSafe(candidate) ? candidate : null;
    }

    private boolean isSafe(Location loc) {
        World world = loc.getWorld();
        if (world == null) {
            return false;
        }
        Material belowMat = loc.clone().add(0, -1, 0).getBlock().getType();
        if (net.rarsmp.rarutils.util.SafeRtpRules.isBadGround(belowMat)) {
            return false;
        }
        if (!loc.getBlock().isPassable() || !loc.clone().add(0, 1, 0).getBlock().isPassable()
                || !loc.clone().add(0, 2, 0).getBlock().isPassable()) {
            return false;
        }
        if (!net.rarsmp.rarutils.util.SafeRtpRules.hasSkyAccess(loc)) {
            return false;
        }
        return belowMat.isSolid();
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active == null) {
            return;
        }
        active.cancelTasks();
        store.publishCancelPrepare(active.region.getCrossServerTarget(), player.getUniqueId());
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
        }
    }

    public boolean isTeleporting(Player player) {
        return activeTeleports.containsKey(player.getUniqueId());
    }

    public void handleMove(Player player, Location to) {
        ActiveTeleport active = activeTeleports.get(player.getUniqueId());
        if (active != null && active.hasMoved(to)) {
            cancelTeleport(player, true);
        }
    }

    private record CoordinatePick(int x, int z) {
    }

    private record PreparedSpawn(Location location, String worldName, List<int[]> ticketedChunks, int expiryTaskId) {
    }

    private record DirectSpawn(Location location, long atMillis) {
    }

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private final RtpRegionSettings region;
        private final String regionKey;
        private final String regionDisplay;
        private int secondsLeft;
        private int taskId = -1;
        private int waitTaskId = -1;
        private boolean ready;
        private boolean awaiting;
        private int readyX;
        private int readyZ;

        private ActiveTeleport(UUID playerId, Location startLocation, int secondsLeft,
                               RtpRegionSettings region, String regionKey, String regionDisplay) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.secondsLeft = secondsLeft;
            this.region = region;
            this.regionKey = regionKey;
            this.regionDisplay = regionDisplay;
        }

        private CoordinatePick pickCoordinates() {
            int radius = Math.max(50, region.getRadius());
            ThreadLocalRandom random = ThreadLocalRandom.current();
            double angle = random.nextDouble(0, Math.PI * 2);
            double distance = random.nextDouble(Math.max(50, radius * 0.2), radius);
            int x = (int) Math.round(Math.cos(angle) * distance);
            int z = (int) Math.round(Math.sin(angle) * distance);
            return new CoordinatePick(x, z);
        }

        private void beginCountdown(Runnable completion) {
            taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
                Player player = Bukkit.getPlayer(playerId);
                if (player == null || !player.isOnline()) {
                    cancelTasks();
                    activeTeleports.remove(playerId);
                    return;
                }
                if (secondsLeft <= 0) {
                    if (taskId != -1) {
                        Bukkit.getScheduler().cancelTask(taskId);
                        taskId = -1;
                    }
                    completion.run();
                    return;
                }
                MessageUtil.sendFeature(player, plugin.getRtpConfig(), "countdown",
                        "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, plugin.getRtpConfig());
                secondsLeft--;
            }, 0L, 20L);
        }

        private void cancelTasks() {
            if (taskId != -1) {
                Bukkit.getScheduler().cancelTask(taskId);
                taskId = -1;
            }
            if (waitTaskId != -1) {
                Bukkit.getScheduler().cancelTask(waitTaskId);
                waitTaskId = -1;
            }
        }

        private boolean hasMoved(Location to) {
            return TeleportMovement.hasHorizontalMoved(startLocation, to);
        }
    }
}
