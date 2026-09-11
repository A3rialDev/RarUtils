package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerRtpService;
import net.rarsmp.rarutils.guard.RtpZoneService;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.util.DevSettingsUtil;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

public final class RtpTeleportService {

    private static final Duration TITLE_LONG_STAY = Duration.ofDays(1);
    private static final Title.Times TITLE_STATIC_UPDATE = Title.Times.times(Duration.ZERO, TITLE_LONG_STAY, Duration.ZERO);

    public record TeleportRequest(UUID playerId, RtpTargetWorld targetWorld, String regionKey) {
        public TeleportRequest(UUID playerId, RtpTargetWorld targetWorld) {
            this(playerId, targetWorld, null);
        }
    }

    private record CoordinateAttempt(int x, int z) {
    }

    private final RarUtils plugin;
    private final Queue<TeleportRequest> queue = new ConcurrentLinkedQueue<>();
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();
    private long lastStartMs;

    private final Set<UUID> skipCooldownOnce = ConcurrentHashMap.newKeySet();
    private final Set<UUID> suppressArrivalFeedbackOnce = ConcurrentHashMap.newKeySet();

    // If RTP takes longer than expected, show a one-time "queue" excuse (actionbar + chat).
    private final Set<UUID> fakeQueueNotifiedOnce = ConcurrentHashMap.newKeySet();
    private final Map<UUID, BukkitTask> fakeQueueWatchTasks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> rtpQueueSkyDropTasks = new ConcurrentHashMap<>();
    private final Set<UUID> rtpQueueBeamImmune = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> rtpQueueCountdownLastSecond = new ConcurrentHashMap<>();
    private final Map<UUID, RtpTargetWorld> pendingRtpTarget = new ConcurrentHashMap<>();

    public RtpTeleportService(RarUtils plugin) {
        this.plugin = plugin;
        new BukkitRunnable() {
            @Override
            public void run() {
                processQueue();
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    public void enqueueTeleport(Player player, RtpTargetWorld type) {
        enqueue(player, type, null);
    }

    public void enqueueRegionTeleport(Player player, String regionKey) {
        enqueue(player, RtpTargetWorld.OVERWORLD, regionKey);
    }

    private void enqueue(Player player, RtpTargetWorld type, String regionKey) {
        FileConfiguration config = plugin.getRtpConfig();
        if (isBlockedInAfk(player, config)) {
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

        int maxConcurrent = Math.max(1, config.getInt("teleport.queue.max-concurrent", 1));
        boolean systemBusy = activeTeleports.size() >= maxConcurrent || !queue.isEmpty();
        if (!systemBusy) {
            startTeleport(player, type, regionKey);
            return;
        }

        TeleportRequest request = new TeleportRequest(player.getUniqueId(), type, regionKey);
        queue.add(request);
        UUID playerId = player.getUniqueId();
        fakeQueueNotifiedOnce.remove(playerId);
        scheduleFakeQueueWatch(playerId, () -> queuePositionFor(request));
    }

    private void scheduleFakeQueueWatch(UUID playerId, IntSupplier positionSupplier) {
        cancelFakeQueueWatch(playerId);
        FileConfiguration config = plugin.getRtpConfig();
        long delayTicks = Math.max(1L, config.getLong("teleport.queue.stuck-at-one-after-seconds", 8L) * 20L);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            fakeQueueWatchTasks.remove(playerId);
            if (fakeQueueNotifiedOnce.contains(playerId)) {
                return;
            }
            Player online = Bukkit.getPlayer(playerId);
            if (online == null || !online.isOnline()) {
                return;
            }
            if (!isWaitingForRtp(playerId)) {
                return;
            }
            notifyFakeQueue(online, config, positionSupplier.getAsInt());
        }, delayTicks);
        fakeQueueWatchTasks.put(playerId, task);
    }

    private void cancelFakeQueueWatch(UUID playerId) {
        BukkitTask task = fakeQueueWatchTasks.remove(playerId);
        if (task != null) {
            task.cancel();
        }
    }

    private void clearFakeQueueTracking(UUID playerId) {
        cancelFakeQueueWatch(playerId);
        fakeQueueNotifiedOnce.remove(playerId);
    }

    private boolean isWaitingForRtp(UUID playerId) {
        if (isQueued(playerId)) {
            return true;
        }
        if (activeTeleports.containsKey(playerId)) {
            return true;
        }
        CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
        Player player = Bukkit.getPlayer(playerId);
        return crossRtp != null && player != null && crossRtp.isTeleporting(player);
    }

    private int queuePositionFor(TeleportRequest request) {
        if (!queue.contains(request)) {
            return 1;
        }
        return Math.max(1, activeTeleports.size() + indexOfRequest(request));
    }

    private void notifyFakeQueue(Player player, FileConfiguration config, int position) {
        UUID playerId = player.getUniqueId();
        if (fakeQueueNotifiedOnce.contains(playerId)) {
            return;
        }
        fakeQueueNotifiedOnce.add(playerId);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
        MessageUtil.sendFeature(player, config, "queued-added-actionbar",
                "{position}", String.valueOf(Math.max(1, position)));
    }

    /** Schedules the one-time "still waiting" queue excuse (actionbar only). */
    public void scheduleSlowRtpExcuse(UUID playerId, IntSupplier positionSupplier) {
        scheduleFakeQueueWatch(playerId, positionSupplier);
    }

    public void clearSlowRtpExcuse(UUID playerId) {
        clearFakeQueueTracking(playerId);
    }

    public void cancelTeleport(Player player, boolean moved) {
        CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
        if (crossRtp != null && crossRtp.isTeleporting(player)) {
            crossRtp.cancelTeleport(player, moved);
            pendingRtpTarget.remove(player.getUniqueId());
            clearFakeQueueTracking(player.getUniqueId());
            return;
        }
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        pendingRtpTarget.remove(player.getUniqueId());
        clearFakeQueueTracking(player.getUniqueId());
        if (moved && active != null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
        }
    }

    public boolean isTeleporting(Player player) {
        CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
        if (crossRtp != null && crossRtp.isTeleporting(player)) {
            return true;
        }
        return activeTeleports.containsKey(player.getUniqueId());
    }

    public void handleMove(Player player, Location to) {
        CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
        if (crossRtp != null) {
            crossRtp.handleMove(player, to);
        }
        ActiveTeleport active = activeTeleports.get(player.getUniqueId());
        if (active != null && active.hasMoved(to)) {
            cancelTeleport(player, true);
        }
    }

    public boolean isQueued(UUID playerId) {
        for (TeleportRequest req : queue) {
            if (req.playerId().equals(playerId)) {
                return true;
            }
        }
        return false;
    }

    private boolean isBusy(Player player) {
        return plugin.getTeleportLockService().isTeleporting(player);
    }

    private void processQueue() {
        FileConfiguration config = plugin.getRtpConfig();
        int maxConcurrent = Math.max(1, config.getInt("teleport.queue.max-concurrent", 1));
        long minIntervalMs = Math.max(0L, config.getLong("teleport.queue.min-interval-ms", 750L));
        if (activeTeleports.size() >= maxConcurrent) {
            return;
        }
        long now = System.currentTimeMillis();
        if (minIntervalMs > 0 && (now - lastStartMs) < minIntervalMs) {
            return;
        }

        TeleportRequest request;
        while ((request = queue.poll()) != null) {
            Player player = Bukkit.getPlayer(request.playerId());
            if (player == null || !player.isOnline()) {
                continue;
            }
            if (isBusy(player)) {
                queue.add(request);
                break;
            }
            startTeleport(player, request.targetWorld(), request.regionKey());
            lastStartMs = now;
            break;
        }
    }

    /**
     * RTP triggered by a guard RTP zone after the zone countdown finishes.
     * Skips queue/countdown/cooldown — the zone already handled the wait.
     */
    public void teleportFromGuardZone(Player player, RtpTargetWorld type) {
        teleportGuardZoneGroup(List.of(player), type);
    }

    /**
     * Teleports every player in the zone to the same safe location.
     */
    public void teleportGuardZoneGroup(List<Player> players, RtpTargetWorld type) {
        List<Player> online = players.stream()
                .filter(player -> player != null && player.isOnline())
                .toList();
        if (online.isEmpty()) {
            return;
        }

        for (Player player : online) {
            skipCooldownOnce.add(player.getUniqueId());
            suppressArrivalFeedbackOnce.add(player.getUniqueId());
        }

        RtpRegionSettings region = resolveRegion(type, null);
        if (region == null) {
            for (Player player : online) {
                MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
                clearGuardZonePending(player);
            }
            return;
        }

        if (region.isServerRtp() && !isLocalServerTarget(region) && plugin.getDatabaseService().isCrossServerEnabled()) {
            CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
            if (crossRtp != null) {
                for (Player player : online) {
                    crossRtp.startCrossServerRtp(player, region, type.configKey());
                }
                return;
            }
        }

        generateAndTeleportGroup(online, region, type);
    }

    private void clearGuardZonePending(Player player) {
        RtpZoneService zone = plugin.getRtpZoneService();
        if (zone != null) {
            zone.clearZoneRtpPending(player);
        }
    }

    private void generateAndTeleportGroup(List<Player> players, RtpRegionSettings region, RtpTargetWorld type) {
        if (region.isSpawnPointMode()) {
            Location spot = resolveSpawnPointLocation(region);
            if (spot == null || spot.getWorld() == null) {
                finishTeleportGroup(players, null);
                return;
            }
            pinAndFinishGroup(players, spot.getWorld(), spot);
            return;
        }
        if (region.isStaticMode()) {
            Location spot = region.toStaticLocation();
            if (spot == null || spot.getWorld() == null) {
                finishTeleportGroup(players, null);
                return;
            }
            pinAndFinishGroup(players, spot.getWorld(), spot);
            return;
        }

        World world = Bukkit.getWorld(region.getWorldName());
        if (world == null) {
            finishTeleportGroup(players, null);
            return;
        }
        Player reference = players.stream().filter(Player::isOnline).findFirst().orElse(null);
        if (reference == null) {
            return;
        }
        tryCandidateBatchGroup(players, reference, world, type, buildCoordinateAttempts(region), 0);
    }

    private void tryCandidateBatchGroup(List<Player> players, Player reference, World world, RtpTargetWorld type,
                                        List<CoordinateAttempt> attempts, int start) {
        if (players.stream().noneMatch(Player::isOnline)) {
            return;
        }
        if (start >= attempts.size()) {
            finishTeleportGroup(players, null);
            return;
        }
        int end = Math.min(attempts.size(), start + CANDIDATE_BATCH_SIZE);
        List<java.util.concurrent.CompletableFuture<?>> loads = new ArrayList<>(end - start);
        for (int i = start; i < end; i++) {
            CoordinateAttempt attempt = attempts.get(i);
            loads.add(world.getChunkAtAsync(attempt.x() >> 4, attempt.z() >> 4, true, true)
                    .exceptionally(error -> null));
        }
        java.util.concurrent.CompletableFuture.allOf(loads.toArray(java.util.concurrent.CompletableFuture[]::new))
                .whenComplete((v, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (players.stream().noneMatch(Player::isOnline)) {
                        return;
                    }
                    for (int i = start; i < end; i++) {
                        CoordinateAttempt attempt = attempts.get(i);
                        Location candidate = findCandidateLocation(world, type, attempt.x(), attempt.z());
                        if (candidate != null && isSafe(candidate)) {
                            pinAndFinishGroup(players, world, candidate);
                            return;
                        }
                    }
                    tryCandidateBatchGroup(players, reference, world, type, attempts, end);
                }));
    }

    private void pinAndFinishGroup(List<Player> players, World world, Location spot) {
        int chunkX = spot.getBlockX() >> 4;
        int chunkZ = spot.getBlockZ() >> 4;
        world.addPluginChunkTicket(chunkX, chunkZ, plugin);
        int radius = plugin.getRtpConfig().getInt("teleport.preload-radius-chunks", 3);
        List<int[]> ring = new ArrayList<>((2 * radius + 1) * (2 * radius + 1) - 1);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx != 0 || dz != 0) {
                    ring.add(new int[]{dx, dz});
                }
            }
        }
        ring.sort(java.util.Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        for (int[] off : ring) {
            world.getChunkAtAsync(chunkX + off[0], chunkZ + off[1], true);
        }
        for (Player player : players) {
            if (player.isOnline()) {
                finishTeleport(player, spot.clone());
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> world.removePluginChunkTicket(chunkX, chunkZ, plugin), 200L);
    }

    private void finishTeleportGroup(List<Player> players, Location safeLocation) {
        for (Player player : players) {
            if (player != null && player.isOnline()) {
                finishTeleport(player, safeLocation);
            }
        }
    }

    public boolean isRtpQueueBeamImmune(UUID playerId) {
        return playerId != null && rtpQueueBeamImmune.contains(playerId);
    }

    /** Hardcoded spawn point for the RTP menu spawn button. */
    public static final String RTP_SPAWN_POINT_ID = "1";

    public void enqueueHardcodedSpawnTeleport(Player player) {
        FileConfiguration config = plugin.getRtpConfig();
        if (isBlockedInAfk(player, config)) {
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

        Location destination = resolveHardcodedSpawnLocation(player);
        if (destination == null) {
            return;
        }

        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            teleportDirectToSpawn(player, destination);
            return;
        }

        Location startLoc = player.getLocation().clone();
        int countdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
        pendingRtpTarget.put(player.getUniqueId(), RtpTargetWorld.SPAWN);
        fakeQueueNotifiedOnce.remove(player.getUniqueId());
        scheduleFakeQueueWatch(player.getUniqueId(), () -> 1);
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds, RtpTargetWorld.SPAWN);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> teleportDirectToSpawn(player, destination));
    }

    private Location resolveHardcodedSpawnLocation(Player player) {
        SpawnTeleportService spawns = plugin.getSpawnTeleportService();
        if (spawns == null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return null;
        }
        if (!spawns.isValidPoint(RTP_SPAWN_POINT_ID)) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-not-found",
                    "{spawn}", RTP_SPAWN_POINT_ID);
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
            return null;
        }
        var point = spawns.getPoint(RTP_SPAWN_POINT_ID);
        if (point != null && point.isFull(64.0)) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-full");
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
            return null;
        }
        Location location = point != null ? point.location() : null;
        if (location == null || location.getWorld() == null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return null;
        }
        return location.clone();
    }

    private void teleportDirectToSpawn(Player player, Location destination) {
        activeTeleports.remove(player.getUniqueId());
        if (!player.isOnline() || destination == null || destination.getWorld() == null) {
            return;
        }
        player.teleportAsync(destination.clone()).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            applyArrivalSuccess(player);
        }));
    }

    private void startTeleport(Player player, RtpTargetWorld type, String regionKey) {
        RtpRegionSettings region = resolveRegion(type, regionKey);
        if (region == null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return;
        }

        if (region.isSpawnPointMode() && !validateSpawnPoint(player, region)) {
            return;
        }

        UUID playerId = player.getUniqueId();
        fakeQueueNotifiedOnce.remove(playerId);
        cancelFakeQueueWatch(playerId);

        // A region pointing at the server we are already on must RTP locally —
        // the proxy refuses to "transfer" a player to their current server, so
        // the cross-server flow would silently do nothing.
        if (region.isServerRtp() && !isLocalServerTarget(region) && plugin.getDatabaseService().isCrossServerEnabled()) {
            CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
            if (crossRtp != null) {
                crossRtp.startCrossServerRtp(player, region, regionKey != null ? regionKey : type.configKey());
                return;
            }
        }

        Location startLoc = player.getLocation().clone();
        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            generateAndTeleport(player, region, type);
            return;
        }
        int countdownSeconds = Math.max(1, plugin.getRtpConfig().getInt("teleport.countdown", 5));
        pendingRtpTarget.put(player.getUniqueId(), type);
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds, type);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> generateAndTeleport(player, region, type));
    }

    private boolean isLocalServerTarget(RtpRegionSettings region) {
        String target = region.getCrossServerTarget();
        if (target == null || target.isBlank()) {
            return false;
        }
        String current = plugin.getCrossServerService() != null
                ? plugin.getCrossServerService().currentServerName()
                : plugin.getDatabaseService().getServerName();
        return current != null && current.trim().equalsIgnoreCase(target.trim());
    }

    private RtpRegionSettings resolveRegion(RtpTargetWorld type, String regionKey) {
        FileConfiguration config = plugin.getRtpConfig();
        if (regionKey != null) {
            return RtpRegionSettings.fromRegionConfig(config, regionKey);
        }
        return RtpRegionSettings.fromConfig(config, type);
    }

    private boolean validateSpawnPoint(Player player, RtpRegionSettings region) {
        SpawnTeleportService spawns = plugin.getSpawnTeleportService();
        if (spawns == null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return false;
        }
        String pointId = region.getSpawnPointId();
        if (!spawns.isValidPoint(pointId)) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-not-found", "{spawn}", pointId);
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
            return false;
        }
        var point = spawns.getPoint(pointId);
        if (point != null && point.isFull(64.0)) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-full");
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
            return false;
        }
        return true;
    }

    private Location resolveSpawnPointLocation(RtpRegionSettings region) {
        SpawnTeleportService spawns = plugin.getSpawnTeleportService();
        if (spawns == null || !region.isSpawnPointMode()) {
            return null;
        }
        var point = spawns.getPoint(region.getSpawnPointId());
        if (point == null || !point.enabled()) {
            return null;
        }
        return point.location();
    }

    private static final int CANDIDATE_BATCH_SIZE = 16;

    private void generateAndTeleport(Player player, RtpRegionSettings region, RtpTargetWorld type) {
        scheduleSlowRtpExcuse(player.getUniqueId(), () -> 1);
        if (region.isSpawnPointMode()) {
            Location spot = resolveSpawnPointLocation(region);
            plugin.getAsyncExecutor().sync(() -> finishTeleport(player, spot == null ? null : spot.clone()));
            return;
        }
        if (region.isStaticMode()) {
            plugin.getAsyncExecutor().sync(() -> finishTeleport(player, region.toStaticLocation()));
            return;
        }

        World world = Bukkit.getWorld(region.getWorldName());
        if (world == null) {
            finishTeleport(player, null);
            return;
        }
        tryCandidateBatch(player, world, type, buildCoordinateAttempts(region), 0);
    }

    /**
     * Loads candidate chunks in parallel batches off the main thread instead of
     * synchronously one by one, then evaluates them on the main thread — no
     * sync-chunk-load lag spike and a much faster safe-spot search.
     */
    private void tryCandidateBatch(Player player, World world, RtpTargetWorld type,
                                   List<CoordinateAttempt> attempts, int start) {
        if (!player.isOnline()) {
            activeTeleports.remove(player.getUniqueId());
            return;
        }
        if (start >= attempts.size()) {
            finishTeleport(player, null);
            return;
        }
        int end = Math.min(attempts.size(), start + CANDIDATE_BATCH_SIZE);
        List<java.util.concurrent.CompletableFuture<?>> loads = new ArrayList<>(end - start);
        for (int i = start; i < end; i++) {
            CoordinateAttempt attempt = attempts.get(i);
            loads.add(world.getChunkAtAsync(attempt.x() >> 4, attempt.z() >> 4, true, true)
                    .exceptionally(error -> null));
        }
        java.util.concurrent.CompletableFuture.allOf(loads.toArray(java.util.concurrent.CompletableFuture[]::new))
                .whenComplete((v, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        activeTeleports.remove(player.getUniqueId());
                        return;
                    }
                    for (int i = start; i < end; i++) {
                        CoordinateAttempt attempt = attempts.get(i);
                        Location candidate = findCandidateLocation(world, type, attempt.x(), attempt.z());
                        if (candidate != null && isSafe(candidate)) {
                            pinAndFinish(player, world, type, candidate);
                            return;
                        }
                    }
                    tryCandidateBatch(player, world, type, attempts, end);
                }));
    }

    private void pinAndFinish(Player player, World world, RtpTargetWorld type, Location spot) {
        int chunkX = spot.getBlockX() >> 4;
        int chunkZ = spot.getBlockZ() >> 4;
        world.addPluginChunkTicket(chunkX, chunkZ, plugin);
        int radius = plugin.getRtpConfig().getInt("teleport.preload-radius-chunks", 3);
        // Sort inner ring first so the closest chunks arrive soonest.
        List<int[]> ring = new ArrayList<>((2 * radius + 1) * (2 * radius + 1) - 1);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx != 0 || dz != 0) ring.add(new int[]{dx, dz});
            }
        }
        ring.sort(java.util.Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1]));
        for (int[] off : ring) {
            world.getChunkAtAsync(chunkX + off[0], chunkZ + off[1], true);
        }
        finishTeleport(player, spot);
        Bukkit.getScheduler().runTaskLater(plugin, () -> world.removePluginChunkTicket(chunkX, chunkZ, plugin), 200L);
    }

    private void finishTeleport(Player player, Location safeLocation) {
        if (!player.isOnline()) {
            return;
        }
        if (safeLocation == null) {
            cancelTeleport(player, false);
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            RtpZoneService zone = plugin.getRtpZoneService();
            if (zone != null) {
                zone.clearZoneRtpPending(player);
            }
            return;
        }

        activeTeleports.remove(player.getUniqueId());
        clearFakeQueueTracking(player.getUniqueId());
        net.rarsmp.rarutils.util.FastArrival.squeeze(plugin, player);

        boolean skyJoin = plugin.getRtpConfig().getBoolean("teleport.sky-join", true);
        World world = safeLocation.getWorld();
        if (skyJoin && world != null) {
            // Teleport above build height first — client dismisses "Loading Terrain"
            // instantly since there are no chunks to render that high. Then drop with a
            // same-dimension teleport which never triggers a loading screen.
            Location skyLoc = safeLocation.clone();
            skyLoc.setY(world.getMaxHeight() + 200);
            player.setGravity(false);
            player.teleportAsync(skyLoc).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    player.setGravity(true);
                    return;
                }
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) return;
                    player.teleportAsync(safeLocation).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        player.setGravity(true);
                        player.setFallDistance(0.0f);
                        applyArrivalSuccess(player);
                    }));
                }, 3L);
            }));
        } else {
            player.teleportAsync(safeLocation).thenRun(() -> plugin.getAsyncExecutor().sync(() -> {
                if (!player.isOnline()) return;
                applyArrivalSuccess(player);
            }));
        }
    }

    /** Applies RTP cooldown, chat message, and sound unless suppressed (e.g. guard RTP zone). */
    public void finishRtpArrival(Player player) {
        if (plugin.getRtpSusTracker() != null) {
            plugin.getRtpSusTracker().recordRtp(player);
        }
        if (!skipCooldownOnce.remove(player.getUniqueId())) {
            plugin.getRtpCooldownService().applyCooldown(player);
        }
        if (suppressArrivalFeedbackOnce.remove(player.getUniqueId())) {
            RtpZoneService zone = plugin.getRtpZoneService();
            if (zone != null) {
                zone.showFightTitle(player);
            }
            return;
        }
        MessageUtil.sendFeature(player, plugin.getRtpConfig(), rtpMessageKey("success", pendingRtpTarget.remove(player.getUniqueId())));
        SoundUtil.play(player, plugin.getRtpConfig(), "teleport-success");
        if (plugin.getToastService() != null) {
            plugin.getToastService().handleEvent(player, "rtp-success");
        }
    }

    private String rtpMessageKey(String base, RtpTargetWorld world) {
        FileConfiguration config = plugin.getRtpConfig();
        if (world != null) {
            String specific = base + "-" + world.configKey();
            if (config.contains("messages." + specific)) {
                return specific;
            }
        }
        return base;
    }

    private void applyArrivalSuccess(Player player) {
        finishRtpArrival(player);
    }

    private List<CoordinateAttempt> buildCoordinateAttempts(RtpRegionSettings region) {
        int radius = region.getRadius();
        int maxTries = plugin.getRtpConfig().getInt("teleport.max-tries", 40);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<CoordinateAttempt> attempts = new ArrayList<>(maxTries);

        for (int i = 0; i < maxTries; i++) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double distance = random.nextDouble(Math.max(50, radius * 0.2), radius);
            int x = (int) Math.round(Math.cos(angle) * distance);
            int z = (int) Math.round(Math.sin(angle) * distance);
            attempts.add(new CoordinateAttempt(x, z));
        }
        return attempts;
    }

    private Location findCandidateLocation(World world, RtpTargetWorld type, int x, int z) {
        if (type == RtpTargetWorld.NETHER) {
            for (int y = 32; y <= 120; y++) {
                Block block = world.getBlockAt(x, y, z);
                Block above = world.getBlockAt(x, y + 1, z);
                Block below = world.getBlockAt(x, y - 1, z);
                if (!block.getType().isAir() || !above.getType().isAir() || !below.getType().isSolid()) {
                    continue;
                }
                return new Location(world, x + 0.5, y, z + 0.5);
            }
            return null;
        }

        if (net.rarsmp.rarutils.util.SafeRtpRules.isWaterColumn(world, x, z)) {
            return null;
        }
        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight() || net.rarsmp.rarutils.util.SafeRtpRules.isAboveNetherRoof(world, y + 1)) {
            return null;
        }
        return new Location(world, x + 0.5, y + 1, z + 0.5);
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

    public record DuelArenaPair(Location first, Location second) {
    }

    /**
     * Finds a moderately flat arena and teleports both players with the sky-drop
     * animation (no RTP countdown). Invokes {@code onBothLanded} once both are down.
     */
    public void teleportRtpQueuePair(Player one, Player two, RtpTargetWorld type, String regionKey,
                                     Runnable onBothLanded) {
        RtpRegionSettings region = resolveRegion(type, regionKey);
        if (region == null) {
            MessageUtil.sendFeature(one, plugin.getRtpConfig(), "no-safe-location");
            MessageUtil.sendFeature(two, plugin.getRtpConfig(), "no-safe-location");
            return;
        }
        if (region.isServerRtp() && !isLocalServerTarget(region)) {
            MessageUtil.sendFeature(one, plugin.getRtpConfig(), "no-safe-location");
            MessageUtil.sendFeature(two, plugin.getRtpConfig(), "no-safe-location");
            return;
        }
        if (region.isStaticMode()) {
            DuelArenaPair pair = buildStaticArenaPair(region.toStaticLocation());
            if (pair == null) {
                MessageUtil.sendFeature(one, plugin.getRtpConfig(), "no-safe-location");
                MessageUtil.sendFeature(two, plugin.getRtpConfig(), "no-safe-location");
                return;
            }
            teleportPairWithSkyJoin(one, two, pair, onBothLanded);
            return;
        }
        World world = Bukkit.getWorld(region.getWorldName());
        if (world == null) {
            MessageUtil.sendFeature(one, plugin.getRtpConfig(), "no-safe-location");
            MessageUtil.sendFeature(two, plugin.getRtpConfig(), "no-safe-location");
            return;
        }
        tryArenaBatch(one, two, world, type, buildCoordinateAttempts(region), 0, onBothLanded);
    }

    private void tryArenaBatch(Player one, Player two, World world, RtpTargetWorld type,
                               List<CoordinateAttempt> attempts, int start, Runnable onBothLanded) {
        if (!one.isOnline() || !two.isOnline()) {
            return;
        }
        if (start >= attempts.size()) {
            MessageUtil.sendFeature(one, plugin.getRtpConfig(), "no-safe-location");
            MessageUtil.sendFeature(two, plugin.getRtpConfig(), "no-safe-location");
            return;
        }
        int end = Math.min(attempts.size(), start + CANDIDATE_BATCH_SIZE);
        List<java.util.concurrent.CompletableFuture<?>> loads = new ArrayList<>(end - start);
        for (int i = start; i < end; i++) {
            CoordinateAttempt attempt = attempts.get(i);
            loads.add(world.getChunkAtAsync(attempt.x() >> 4, attempt.z() >> 4, true, true)
                    .exceptionally(error -> null));
        }
        java.util.concurrent.CompletableFuture.allOf(loads.toArray(java.util.concurrent.CompletableFuture[]::new))
                .whenComplete((v, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!one.isOnline() || !two.isOnline()) {
                        return;
                    }
                    for (int i = start; i < end; i++) {
                        CoordinateAttempt attempt = attempts.get(i);
                        DuelArenaPair pair = buildArenaPair(world, type, attempt.x(), attempt.z());
                        if (pair != null) {
                            pinArenaChunks(world, pair.first());
                            teleportPairWithSkyJoin(one, two, pair, onBothLanded);
                            return;
                        }
                    }
                    tryArenaBatch(one, two, world, type, attempts, end, onBothLanded);
                }));
    }

    private DuelArenaPair buildArenaPair(World world, RtpTargetWorld type, int centerX, int centerZ) {
        Location center = findCandidateLocation(world, type, centerX, centerZ);
        if (center == null || !isSafe(center)) {
            return null;
        }
        int flatRadius = Math.max(1, plugin.getRtpQueueConfig().getInt("settings.flat-check-radius", 3));
        int maxDelta = Math.max(0, plugin.getRtpQueueConfig().getInt("settings.max-height-delta", 2));
        if (!net.rarsmp.rarutils.util.SafeRtpRules.isFlatEnough(
                world, center.getBlockX(), center.getBlockZ(), flatRadius, maxDelta)) {
            return null;
        }
        int separation = Math.max(6, plugin.getRtpQueueConfig().getInt("settings.player-separation", 14));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double half = separation / 2.0;
            Location first = snapToGround(world, type,
                    center.clone().add(Math.cos(angle) * half, 0, Math.sin(angle) * half));
            Location second = snapToGround(world, type,
                    center.clone().add(-Math.cos(angle) * half, 0, -Math.sin(angle) * half));
            if (first != null && second != null && isSafe(first) && isSafe(second)) {
                first.setDirection(second.toVector().subtract(first.toVector()));
                second.setDirection(first.toVector().subtract(second.toVector()));
                return new DuelArenaPair(first, second);
            }
        }
        return null;
    }

    private Location snapToGround(World world, RtpTargetWorld type, Location horizontal) {
        int x = horizontal.getBlockX();
        int z = horizontal.getBlockZ();
        if (type == RtpTargetWorld.NETHER) {
            return findCandidateLocation(world, type, x, z);
        }
        if (net.rarsmp.rarutils.util.SafeRtpRules.isWaterColumn(world, x, z)) {
            return null;
        }
        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight() || net.rarsmp.rarutils.util.SafeRtpRules.isAboveNetherRoof(world, y + 1)) {
            return null;
        }
        return new Location(world, x + 0.5, y + 1, z + 0.5, horizontal.getYaw(), horizontal.getPitch());
    }

    private DuelArenaPair buildStaticArenaPair(Location center) {
        if (center == null || center.getWorld() == null) {
            return null;
        }
        int separation = Math.max(6, plugin.getRtpQueueConfig().getInt("settings.player-separation", 14));
        Location first = center.clone().add(separation / 2.0, 0, 0);
        Location second = center.clone().add(-separation / 2.0, 0, 0);
        first.setDirection(second.toVector().subtract(first.toVector()));
        second.setDirection(first.toVector().subtract(second.toVector()));
        return new DuelArenaPair(first, second);
    }

    private void pinArenaChunks(World world, Location spot) {
        int chunkX = spot.getBlockX() >> 4;
        int chunkZ = spot.getBlockZ() >> 4;
        world.addPluginChunkTicket(chunkX, chunkZ, plugin);
        int radius = plugin.getRtpConfig().getInt("teleport.preload-radius-chunks", 3);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx != 0 || dz != 0) {
                    world.getChunkAtAsync(chunkX + dx, chunkZ + dz, true);
                }
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> world.removePluginChunkTicket(chunkX, chunkZ, plugin), 200L);
    }

    private void teleportPairWithSkyJoin(Player one, Player two, DuelArenaPair pair, Runnable onBothLanded) {
        java.util.concurrent.atomic.AtomicInteger landed = new java.util.concurrent.atomic.AtomicInteger(0);
        Runnable checkBoth = () -> {
            if (landed.incrementAndGet() >= 2 && onBothLanded != null) {
                Bukkit.getScheduler().runTask(plugin, onBothLanded);
            }
        };
        teleportRtpQueueSkyDrop(one, pair.first(), checkBoth);
        teleportRtpQueueSkyDrop(two, pair.second(), checkBoth);
    }

    /** Runs the visible match countdown (title only) before arena teleport. */
    public void runRtpQueueMatchCountdown(Player one, Player two, Runnable onComplete) {
        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, one)
                || DevSettingsUtil.bypassesTeleportCountdown(plugin, two)) {
            onComplete.run();
            return;
        }
        int seconds = Math.max(1, plugin.getRtpQueueConfig().getInt("settings.countdown-seconds", 5));
        runRtpQueueCountdown(one, two, seconds, onComplete);
    }

    private void runRtpQueueCountdown(Player one, Player two, int seconds, Runnable onComplete) {
        if (!one.isOnline() || !two.isOnline()) {
            dismissRtpQueueCountdownTitle(one);
            dismissRtpQueueCountdownTitle(two);
            return;
        }
        if (seconds <= 0) {
            dismissRtpQueueCountdownTitle(one);
            dismissRtpQueueCountdownTitle(two);
            onComplete.run();
            return;
        }
        showRtpQueueCountdownTitle(one, seconds);
        showRtpQueueCountdownTitle(two, seconds);
        SoundUtil.play(one, plugin.getRtpQueueConfig(), "countdown-tick");
        SoundUtil.play(two, plugin.getRtpQueueConfig(), "countdown-tick");
        Bukkit.getScheduler().runTaskLater(plugin, () -> runRtpQueueCountdown(one, two, seconds - 1, onComplete), 20L);
    }

    private void showRtpQueueCountdownTitle(Player player, int seconds) {
        UUID uuid = player.getUniqueId();
        Integer last = rtpQueueCountdownLastSecond.get(uuid);
        if (last != null && last == seconds) {
            return;
        }
        rtpQueueCountdownLastSecond.put(uuid, seconds);

        FileConfiguration config = plugin.getRtpQueueConfig();
        String accent = config.getString("accent", "&#FF6B22");
        String titleRaw = config.getString("messages.countdown-title.message", "{accent}&lRTPQUEUE")
                .replace("{accent}", accent);
        String subtitleRaw = config.getString("messages.countdown-subtitle.message", "&#FFFFFFTeleporting in &#FFFFFF{seconds}")
                .replace("{accent}", accent)
                .replace("{seconds}", String.valueOf(Math.max(0, seconds)));

        boolean initial = last == null;
        int fadeInMs = Math.max(0, config.getInt("settings.countdown-fade-in-ms", 500));
        int fadeOutMs = Math.max(0, config.getInt("settings.countdown-fade-out-ms", 500));
        Title.Times times = initial
                ? Title.Times.times(Duration.ofMillis(fadeInMs), TITLE_LONG_STAY, Duration.ofMillis(fadeOutMs))
                : TITLE_STATIC_UPDATE;

        player.showTitle(Title.title(TextUtil.parse(titleRaw), TextUtil.parse(subtitleRaw), times));
    }

    private void clearRtpQueueCountdown(Player player) {
        dismissRtpQueueCountdownTitle(player);
    }

    private void dismissRtpQueueCountdownTitle(Player player) {
        if (player == null) {
            return;
        }
        rtpQueueCountdownLastSecond.remove(player.getUniqueId());
        FileConfiguration config = plugin.getRtpQueueConfig();
        int fadeOutMs = Math.max(0, config.getInt("settings.countdown-fade-out-ms", 500));
        Title.Times fadeOut = Title.Times.times(Duration.ZERO, Duration.ZERO, Duration.ofMillis(fadeOutMs));
        player.showTitle(Title.title(Component.empty(), Component.empty(), fadeOut));
        player.clearTitle();
    }

    public void showRtpQueueFightTitle(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        FileConfiguration config = plugin.getRtpQueueConfig();
        String accent = config.getString("accent", "&#FF6B22");
        String titleRaw = config.getString("messages.fight-title.message", "{accent}&lFIGHT!")
                .replace("{accent}", accent);
        Title.Times times = Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1200), Duration.ofMillis(400));
        player.showTitle(Title.title(TextUtil.parse(titleRaw), Component.empty(), times));
    }

    private void teleportRtpQueueSkyDrop(Player player, Location safeLocation, Runnable onComplete) {
        if (player == null || !player.isOnline() || safeLocation == null || safeLocation.getWorld() == null) {
            return;
        }
        net.rarsmp.rarutils.util.FastArrival.squeeze(plugin, player);
        cancelRtpQueueSkyDrop(player);

        FileConfiguration config = plugin.getRtpQueueConfig();
        World world = safeLocation.getWorld();
        int beamHeight = Math.max(15, config.getInt("settings.beam-height",
                config.getInt("settings.sky-drop-height", 30)));
        int durationTicks = Math.max(20, config.getInt("settings.beam-duration-seconds", 3) * 20);
        double endY = safeLocation.getY();
        double startY = Math.min(world.getMaxHeight() - 10, endY + beamHeight);

        Location beamStart = safeLocation.clone();
        beamStart.setY(startY);

        UUID playerId = player.getUniqueId();
        rtpQueueBeamImmune.add(playerId);
        player.setGravity(false);
        player.setFallDistance(0.0f);

        player.teleportAsync(beamStart).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                cancelRtpQueueSkyDrop(player);
                return;
            }
            startRtpQueueBeamDescent(player, safeLocation, startY, endY, durationTicks, onComplete);
        }));
    }

    private void startRtpQueueBeamDescent(Player player, Location target, double startY, double endY,
                                          int durationTicks, Runnable onComplete) {
        cancelRtpQueueSkyDropTask(player);
        UUID playerId = player.getUniqueId();
        World world = target.getWorld();

        BukkitTask task = new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                tick++;
                if (!player.isOnline()) {
                    cancelRtpQueueSkyDrop(player);
                    return;
                }
                double progress = Math.min(1.0, tick / (double) durationTicks);
                double eased = 1.0 - Math.pow(1.0 - progress, 3.0);
                double y = startY - (startY - endY) * eased;

                Location current = target.clone();
                current.setY(y);
                current.setYaw(player.getLocation().getYaw());
                current.setPitch(player.getLocation().getPitch());
                player.teleport(current);
                player.setFallDistance(0.0f);

                if (progress >= 1.0) {
                    cancelRtpQueueSkyDropTask(player);
                    player.teleportAsync(target).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) {
                            rtpQueueBeamImmune.remove(playerId);
                            return;
                        }
                        player.setGravity(true);
                        player.setFallDistance(0.0f);
                        Bukkit.getScheduler().runTaskLater(plugin, () -> rtpQueueBeamImmune.remove(playerId), 30L);
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    }));
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        rtpQueueSkyDropTasks.put(playerId, task);
    }

    private static void spawnRtpQueueBeamParticles(World world, Location playerLoc, double progress) {
        Location below = playerLoc.clone().subtract(0, 1.2, 0);
        Location above = playerLoc.clone().add(0, 0.8, 0);
        world.spawnParticle(Particle.END_ROD, above, 2, 0.15, 0.35, 0.15, 0.01);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, playerLoc, 3, 0.25, 0.4, 0.25, 0.01);
        world.spawnParticle(Particle.WAX_OFF, below, 6, 0.35, 0.08, 0.35, 0.02);
        if (progress > 0.65) {
            world.spawnParticle(Particle.CLOUD, below, 2, 0.2, 0.05, 0.2, 0.01);
        }
    }

    private void cancelRtpQueueSkyDropTask(Player player) {
        if (player == null) {
            return;
        }
        BukkitTask task = rtpQueueSkyDropTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    public void cancelRtpQueueSkyDrop(Player player) {
        if (player == null) {
            return;
        }
        cancelRtpQueueSkyDropTask(player);
        rtpQueueBeamImmune.remove(player.getUniqueId());
        if (player.isOnline()) {
            player.setGravity(true);
            player.removePotionEffect(PotionEffectType.SLOW_FALLING);
        }
    }

    public void teleportWithSkyJoin(Player player, Location safeLocation, Runnable onComplete) {
        if (player == null || !player.isOnline() || safeLocation == null) {
            return;
        }
        net.rarsmp.rarutils.util.FastArrival.squeeze(plugin, player);
        boolean skyJoin = plugin.getRtpConfig().getBoolean("teleport.sky-join", true);
        World world = safeLocation.getWorld();
        if (skyJoin && world != null) {
            Location skyLoc = safeLocation.clone();
            skyLoc.setY(world.getMaxHeight() + 200);
            player.setGravity(false);
            player.teleportAsync(skyLoc).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    player.setGravity(true);
                    return;
                }
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    player.teleportAsync(safeLocation).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) {
                            return;
                        }
                        player.setGravity(true);
                        player.setFallDistance(0.0f);
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    }));
                }, 3L);
            }));
        } else {
            player.teleportAsync(safeLocation).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && onComplete != null) {
                    onComplete.run();
                }
            }));
        }
    }

    private int indexOfRequest(TeleportRequest target) {
        int i = 1;
        for (TeleportRequest req : queue) {
            if (req == target) {
                return i;
            }
            i++;
        }
        return queue.size();
    }

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private final RtpTargetWorld targetWorld;
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, int secondsLeft, RtpTargetWorld targetWorld) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.secondsLeft = secondsLeft;
            this.targetWorld = targetWorld;
        }

        private void beginCountdown(Runnable completion) {
            taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
                Player player = Bukkit.getPlayer(playerId);
                if (player == null || !player.isOnline()) {
                    cancelTasks();
                    activeTeleports.remove(playerId);
                    pendingRtpTarget.remove(playerId);
                    return;
                }
                if (secondsLeft <= 0) {
                    cancelTasks();
                    completion.run();
                    return;
                }
                MessageUtil.sendFeature(player, plugin.getRtpConfig(), rtpMessageKey("countdown", targetWorld),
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
        }

        private boolean hasMoved(Location to) {
            return TeleportMovement.hasHorizontalMoved(startLocation, to);
        }
    }

    private boolean isBlockedInAfk(Player player, FileConfiguration config) {
        if (plugin.getAfkZoneService() == null) {
            return false;
        }
        if (!plugin.getAfkZoneService().isInAfkZone(player)) {
            return false;
        }
        MessageUtil.sendFeature(player, config, "blocked-in-afk");
        SoundUtil.play(player, config, "teleport-cancel");
        return true;
    }
}
