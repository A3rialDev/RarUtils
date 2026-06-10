package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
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

    private final RarUtils plugin;
    private final CrossServerRtpStore store;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();
    private final Map<UUID, PreparedSpawn> preparedSpawns = new HashMap<>();
    private final Map<UUID, Long> recentDirectSpawns = new HashMap<>();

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
        for (ActiveTeleport active : activeTeleports.values()) {
            active.cancelTasks();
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
        if (TeleportMovement.isFalling(player)) {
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

        // Ask the destination to resolve a safe spot and preload its chunks while
        // the countdown runs, so the transfer itself is instant.
        store.publishPrepare(new CrossServerRtpPrepare(
                player.getUniqueId(),
                plugin.getCrossServerService().currentServerName(),
                region.getCrossServerTarget(),
                region.getWorldName(),
                region.getRadius(),
                active.regionKey,
                regionDisplay,
                System.currentTimeMillis()));

        active.beginCountdown(() -> onCountdownComplete(active));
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
        String body = config.getString("messages.transferring.message",
                "{prefix} &#AAAAAATeleporting to &#22ff5f{region}&#AAAAAA...");
        String prefix = config.getString("prefix", "&#22ff5f&lRTP &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body.replace("{region}", active.regionDisplay), MessageDelivery.BOTH);

        plugin.getCrossServerService().connectPlayer(player, active.region.getCrossServerTarget());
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
        tryPrepareAttempt(request, world, attempts, 0);
    }

    private void tryPrepareAttempt(CrossServerRtpPrepare request, World world,
                                   List<CoordinatePick> attempts, int index) {
        if (index >= attempts.size()) {
            store.publishReady(request.originServer(), request.playerUuid(), false, 0, 0);
            return;
        }
        CoordinatePick pick = attempts.get(index);
        world.getChunkAtAsync(pick.x() >> 4, pick.z() >> 4, true).whenComplete((chunk, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Location safe = error == null ? findSafeLocation(world, pick.x(), pick.z()) : null;
                    if (safe == null) {
                        tryPrepareAttempt(request, world, attempts, index + 1);
                        return;
                    }
                    pinAndConfirm(request, world, safe);
                }));
    }

    private void pinAndConfirm(CrossServerRtpPrepare request, World world, Location location) {
        int radius = Math.max(0, plugin.getRtpConfig().getInt("cross-server.preload-radius-chunks", 2));
        int chunkX = location.getBlockX() >> 4;
        int chunkZ = location.getBlockZ() >> 4;
        List<CompletableFuture<Chunk>> futures = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                futures.add(world.getChunkAtAsync(chunkX + dx, chunkZ + dz, true));
            }
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).whenComplete((v, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    releasePrepared(request.playerUuid());
                    List<int[]> ticketed = new ArrayList<>();
                    for (int dx = -radius; dx <= radius; dx++) {
                        for (int dz = -radius; dz <= radius; dz++) {
                            int cx = chunkX + dx;
                            int cz = chunkZ + dz;
                            world.addPluginChunkTicket(cx, cz, plugin);
                            ticketed.add(new int[]{cx, cz});
                        }
                    }
                    long expirySeconds = Math.max(5L,
                            plugin.getRtpConfig().getLong("cross-server.prepared-expiry-seconds", 30L));
                    int expiryTaskId = Bukkit.getScheduler().runTaskLater(plugin,
                            () -> releasePrepared(request.playerUuid()), expirySeconds * 20L).getTaskId();
                    preparedSpawns.put(request.playerUuid(),
                            new PreparedSpawn(location, world.getName(), ticketed, expiryTaskId));
                    store.publishReady(request.originServer(), request.playerUuid(), true,
                            location.getBlockX(), location.getBlockZ());
                }));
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
        recentDirectSpawns.entrySet().removeIf(entry -> now - entry.getValue() > DIRECT_SPAWN_GRACE_MS);
        recentDirectSpawns.put(playerUuid, now);
        // Keep the area pinned briefly while the client streams it in.
        Bukkit.getScheduler().runTaskLater(plugin, () -> releaseTickets(prepared), 200L);
        // The redis fallback record is no longer needed.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> store.take(playerUuid));
        return prepared.location().clone();
    }

    public void handleJoin(Player player) {
        Long directSpawnAt = recentDirectSpawns.remove(player.getUniqueId());
        if (directSpawnAt != null && System.currentTimeMillis() - directSpawnAt < DIRECT_SPAWN_GRACE_MS) {
            plugin.getRtpCooldownService().applyCooldown(player);
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "success");
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-success");
            return;
        }
        if (!store.isAvailable()) {
            return;
        }
        CrossServerRtpPending pending = store.take(player.getUniqueId());
        if (pending == null) {
            return;
        }
        long timeout = plugin.getRtpConfig().getLong("cross-server.join-teleport-timeout-ms", 2500L);
        if (System.currentTimeMillis() - pending.createdAtMillis() > timeout) {
            return;
        }
        processArrival(player, pending);
    }

    private void processArrival(Player player, CrossServerRtpPending pending) {
        boolean hide = plugin.getRtpConfig().getBoolean("cross-server.hide-during-teleport", true);
        if (hide) {
            player.setInvisible(true);
        }

        prepareDestination(pending).thenAccept(location -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (hide) {
                player.setInvisible(false);
            }
            if (location == null) {
                MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
                return;
            }
            player.teleportAsync(location).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                plugin.getRtpCooldownService().applyCooldown(player);
                MessageUtil.sendFeature(player, plugin.getRtpConfig(), "success");
                SoundUtil.play(player, plugin.getRtpConfig(), "teleport-success");
            }));
        }));
    }

    private CompletableFuture<Location> prepareDestination(CrossServerRtpPending pending) {
        return CompletableFuture.supplyAsync(() -> {
            World world = Bukkit.getWorld(pending.worldName());
            if (world == null) {
                return null;
            }
            int radius = Math.max(0, plugin.getRtpConfig().getInt("cross-server.preload-radius-chunks", 2));
            int chunkX = pending.x() >> 4;
            int chunkZ = pending.z() >> 4;
            List<CompletableFuture<Chunk>> futures = new ArrayList<>();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    futures.add(world.getChunkAtAsync(chunkX + dx, chunkZ + dz, true));
                }
            }
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
            return findSafeLocation(world, pending.x(), pending.z());
        });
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
        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight()) {
            return null;
        }
        Location candidate = new Location(world, x + 0.5, y + 1, z + 0.5);
        if (!isSafe(candidate)) {
            for (int offset = 1; offset <= 6; offset++) {
                Location up = candidate.clone().add(0, offset, 0);
                if (isSafe(up)) {
                    return up;
                }
            }
            return null;
        }
        return candidate;
    }

    private boolean isSafe(Location loc) {
        World world = loc.getWorld();
        if (world == null) {
            return false;
        }
        Material belowMat = loc.clone().add(0, -1, 0).getBlock().getType();
        if (belowMat == Material.LAVA || belowMat == Material.WATER || belowMat == Material.FIRE
                || belowMat == Material.CACTUS || belowMat == Material.MAGMA_BLOCK || belowMat == Material.POWDER_SNOW) {
            return false;
        }
        if (!loc.getBlock().isPassable() || !loc.clone().add(0, 1, 0).getBlock().isPassable()
                || !loc.clone().add(0, 2, 0).getBlock().isPassable()) {
            return false;
        }
        return belowMat.isSolid();
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
            store.publishCancelPrepare(active.region.getCrossServerTarget(), player.getUniqueId());
        }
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
