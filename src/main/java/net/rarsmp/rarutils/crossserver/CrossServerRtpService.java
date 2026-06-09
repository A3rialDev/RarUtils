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

    private final RarUtils plugin;
    private final CrossServerRtpStore store;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();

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
    }

    public void shutdown() {
        for (ActiveTeleport active : activeTeleports.values()) {
            active.cancelTasks();
        }
        activeTeleports.clear();
    }

    public boolean hasPending(UUID playerUuid) {
        return store.peek(playerUuid) != null;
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
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds, region);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> completeOriginTeleport(player, region, regionKey, regionDisplay, active.pickCoordinates()));
    }

    public void handleJoin(Player player) {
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

    private void completeOriginTeleport(Player player, RtpRegionSettings region, String regionKey,
                                        String regionDisplay, CoordinatePick coordinates) {
        if (!player.isOnline()) {
            return;
        }
        activeTeleports.remove(player.getUniqueId());

        CrossServerRtpPending pending = new CrossServerRtpPending(
                player.getUniqueId(),
                region.getCrossServerTarget(),
                region.getWorldName(),
                coordinates.x(),
                coordinates.z(),
                regionKey,
                regionDisplay,
                System.currentTimeMillis());
        store.save(pending);

        FileConfiguration config = plugin.getRtpConfig();
        String body = config.getString("messages.transferring.message",
                "{prefix} &#AAAAAATeleporting to &#22ff5f{region}&#AAAAAA...");
        String prefix = config.getString("prefix", "&#22ff5f&lRTP &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body.replace("{region}", regionDisplay), MessageDelivery.BOTH);

        plugin.getCrossServerService().connectPlayer(player, region.getCrossServerTarget());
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

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private final RtpRegionSettings region;
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, int secondsLeft, RtpRegionSettings region) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.secondsLeft = secondsLeft;
            this.region = region;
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
                    cancelTasks();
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
        }

        private boolean hasMoved(Location to) {
            return TeleportMovement.hasHorizontalMoved(startLocation, to);
        }
    }
}
