package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerRtpService;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

public final class RtpTeleportService {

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

        int maxConcurrent = Math.max(1, config.getInt("teleport.queue.max-concurrent", 1));
        boolean systemBusy = activeTeleports.size() >= maxConcurrent || !queue.isEmpty();
        if (!systemBusy) {
            startTeleport(player, type, regionKey);
            return;
        }

        TeleportRequest request = new TeleportRequest(player.getUniqueId(), type, regionKey);
        queue.add(request);
        int position = activeTeleports.size() + queue.size();
        if (position >= 2) {
            UUID playerId = player.getUniqueId();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!queue.contains(request)) {
                    return;
                }
                Player online = Bukkit.getPlayer(playerId);
                if (online == null || !online.isOnline()) {
                    return;
                }
                int livePosition = activeTeleports.size() + indexOfRequest(request);
                if (livePosition >= 2) {
                    MessageUtil.sendFeature(online, config, "queued", "{position}", String.valueOf(livePosition));
                }
            }, 20L);
        }
    }

    public void cancelTeleport(Player player, boolean moved) {
        CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
        if (crossRtp != null && crossRtp.isTeleporting(player)) {
            crossRtp.cancelTeleport(player, moved);
            return;
        }
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (moved) {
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

    private void startTeleport(Player player, RtpTargetWorld type, String regionKey) {
        RtpRegionSettings region = resolveRegion(type, regionKey);
        if (region == null) {
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return;
        }

        if (region.isServerRtp() && plugin.getDatabaseService().isCrossServerEnabled()) {
            CrossServerRtpService crossRtp = plugin.getCrossServerRtpService();
            if (crossRtp != null) {
                crossRtp.startCrossServerRtp(player, region, regionKey != null ? regionKey : type.configKey());
                return;
            }
        }

        Location startLoc = player.getLocation().clone();
        int countdownSeconds = Math.max(1, plugin.getRtpConfig().getInt("teleport.countdown", 5));
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> generateAndTeleport(player, region, type));
    }

    private RtpRegionSettings resolveRegion(RtpTargetWorld type, String regionKey) {
        FileConfiguration config = plugin.getRtpConfig();
        if (regionKey != null) {
            return RtpRegionSettings.fromRegionConfig(config, regionKey);
        }
        return RtpRegionSettings.fromConfig(config, type);
    }

    private void generateAndTeleport(Player player, RtpRegionSettings region, RtpTargetWorld type) {
        if (region.isStaticMode()) {
            plugin.getAsyncExecutor().sync(() -> finishTeleport(player, region.toStaticLocation()));
            return;
        }

        plugin.getAsyncExecutor().supplyAsync(() -> buildCoordinateAttempts(region))
                .thenAccept(attempts -> plugin.getAsyncExecutor().sync(() -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    Location safeLocation = findSafeLocation(region, type, attempts);
                    finishTeleport(player, safeLocation);
                }));
    }

    private void finishTeleport(Player player, Location safeLocation) {
        if (!player.isOnline()) {
            return;
        }
        if (safeLocation == null) {
            cancelTeleport(player, false);
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "no-safe-location");
            return;
        }

        activeTeleports.remove(player.getUniqueId());
        player.teleportAsync(safeLocation).thenRun(() -> plugin.getAsyncExecutor().sync(() -> {
            if (!player.isOnline()) {
                return;
            }
            plugin.getRtpCooldownService().applyCooldown(player);
            MessageUtil.sendFeature(player, plugin.getRtpConfig(), "success");
            SoundUtil.play(player, plugin.getRtpConfig(), "teleport-success");
        }));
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

    private Location findSafeLocation(RtpRegionSettings region, RtpTargetWorld type, List<CoordinateAttempt> attempts) {
        World world = Bukkit.getWorld(region.getWorldName());
        if (world == null) {
            return null;
        }

        for (CoordinateAttempt attempt : attempts) {
            Location candidate = findCandidateLocation(world, type, attempt.x(), attempt.z());
            if (candidate != null && isSafe(candidate)) {
                return candidate;
            }
        }
        return null;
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

        int y = world.getHighestBlockYAt(x, z);
        if (y <= world.getMinHeight()) {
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
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, int secondsLeft) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.secondsLeft = secondsLeft;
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
                    cancelTasks();
                    completion.run();
                    return;
                }
                MessageUtil.sendFeature(player, plugin.getRtpConfig(), "countdown", "{seconds}", String.valueOf(secondsLeft));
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
}
