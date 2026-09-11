package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.DevSettingsUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AfkTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();
    private final Map<UUID, Location> returnLocations = new HashMap<>();

    private volatile List<String> cachedPointIds = List.of();
    private volatile Map<String, AfkPoint> cachedPoints = Map.of();
    private volatile int cachedCountdownSeconds = 5;

    public AfkTeleportService(RarUtils plugin) {
        this.plugin = plugin;
        rebuildCache();
    }

    public void rebuildCache() {
        FileConfiguration config = plugin.getShardshopConfig();
        Map<String, AfkPoint> points = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("points");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                AfkPoint point = AfkPoint.fromConfig(config, id);
                if (point != null) {
                    points.put(id, point);
                }
            }
        }

        List<String> ids;
        if (!points.isEmpty()) {
            ids = List.copyOf(points.keySet());
        } else {
            ids = List.copyOf(config.getStringList("gui.pages"));
        }

        cachedPointIds = ids;
        cachedPoints = Map.copyOf(points);
        cachedCountdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
    }

    public List<String> getPointIds() {
        return cachedPointIds;
    }

    public AfkPoint getPoint(String pointId) {
        return cachedPoints.get(pointId);
    }

    public boolean isValidPoint(String pointId) {
        AfkPoint point = cachedPoints.get(pointId);
        return point != null && point.enabled();
    }

    public boolean hasEnabledPoints() {
        for (String id : cachedPointIds) {
            AfkPoint point = cachedPoints.get(id);
            if (point != null && point.enabled()) {
                return true;
            }
        }
        return false;
    }

    public boolean isInAfkZone(Player player) {
        return plugin.getAfkZoneService().isInAfkZone(player);
    }

    public void teleport(Player player) {
        if (isInAfkZone(player)) {
            leaveAfk(player);
            return;
        }
        Location destination = resolveAfkDestination(player, true);
        if (destination == null) {
            return;
        }
        returnLocations.put(player.getUniqueId(), player.getLocation().clone());
        beginTeleport(player, destination, false);
    }

    public void teleportImmediate(Player player) {
        if (isInAfkZone(player)) {
            leaveAfk(player);
            return;
        }
        Location destination = resolveAfkDestination(player, true);
        if (destination == null) {
            return;
        }
        returnLocations.put(player.getUniqueId(), player.getLocation().clone());
        beginTeleport(player, destination, true);
    }

    /** Idle auto-teleport: instant, no countdown or arrival messages. */
    public void teleportIdle(Player player) {
        if (player == null || !player.isOnline() || isInAfkZone(player)) {
            return;
        }
        if (isTeleporting(player)) {
            return;
        }
        if (plugin.getTeleportLockService() != null && plugin.getTeleportLockService().isTeleporting(player)) {
            return;
        }
        if (TeleportMovement.isFalling(player)) {
            return;
        }
        Location destination = resolveAfkDestination(player, false);
        if (destination == null) {
            return;
        }
        returnLocations.put(player.getUniqueId(), player.getLocation().clone());
        player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getAfkZoneService().refresh(player);
            }
        }));
    }

    private Location resolveAfkDestination(Player player, boolean notifyIfMissing) {
        List<String> available = new ArrayList<>();
        for (String id : cachedPointIds) {
            AfkPoint point = cachedPoints.get(id);
            if (point != null && point.enabled() && !point.isFull(plugin)) {
                available.add(id);
            }
        }
        if (!available.isEmpty()) {
            String chosen = available.get(ThreadLocalRandom.current().nextInt(available.size()));
            AfkPoint point = cachedPoints.get(chosen);
            return point != null ? point.location() : null;
        }
        Location worldSpawn = plugin.getAfkZoneService().worldTeleportLocation();
        if (worldSpawn != null) {
            return worldSpawn;
        }
        if (notifyIfMissing) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-no-spawns");
        }
        return null;
    }

    public void teleportToPoint(Player player, String pointId) {
        FileConfiguration config = plugin.getShardshopConfig();
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (TeleportMovement.isFalling(player)) {
            return;
        }

        AfkPoint point = cachedPoints.get(pointId);
        if (point == null || !point.enabled()) {
            MessageUtil.sendFeature(player, config, "afk-not-found", "{spawn}", pointId);
            return;
        }
        if (point.isFull(plugin)) {
            MessageUtil.sendFeature(player, config, "afk-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }

        if (isInAfkZone(player)) {
            leaveAfk(player);
            return;
        }

        returnLocations.put(player.getUniqueId(), player.getLocation().clone());
        beginTeleport(player, point.location(), false);
    }

    public void teleportToPointImmediate(Player player, String pointId) {
        FileConfiguration config = plugin.getShardshopConfig();
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (TeleportMovement.isFalling(player)) {
            return;
        }

        AfkPoint point = cachedPoints.get(pointId);
        if (point == null || !point.enabled()) {
            MessageUtil.sendFeature(player, config, "afk-not-found", "{spawn}", pointId);
            return;
        }
        if (point.isFull(plugin)) {
            MessageUtil.sendFeature(player, config, "afk-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }

        if (isInAfkZone(player)) {
            leaveAfk(player);
            return;
        }

        returnLocations.put(player.getUniqueId(), player.getLocation().clone());
        beginTeleport(player, point.location(), true);
    }

    public void leaveAfk(Player player) {
        Location destination = returnLocations.remove(player.getUniqueId());
        if (destination == null || destination.getWorld() == null) {
            if (plugin.getSpawnTeleportService() != null) {
                destination = plugin.getSpawnTeleportService().defaultSpawnLocation();
            } else {
                destination = Bukkit.getWorlds().getFirst().getSpawnLocation();
            }
        }
        beginTeleport(player, destination, false);
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active == null) {
            return;
        }
        active.cancelTasks();
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getShardshopConfig(), "teleport-cancel");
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

    public void shutdown() {
        boolean restarting = plugin.getCrossServerLimboService() != null
                && plugin.getCrossServerLimboService().isRestarting();
        for (UUID uuid : activeTeleports.keySet().toArray(UUID[]::new)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                cancelTeleport(player, false);
                if (restarting) {
                    SoundUtil.play(player, plugin.getShardshopConfig(), "teleport-cancel");
                }
            }
        }
        activeTeleports.clear();
    }

    private void beginTeleport(Player player, Location destination, boolean immediate) {
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            FileConfiguration config = plugin.getShardshopConfig();
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (immediate || DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            activeTeleports.remove(player.getUniqueId());
            player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                SoundUtil.play(player, plugin.getShardshopConfig(), "teleport-success");
                plugin.getAfkZoneService().refresh(player);
            }));
            return;
        }
        Location startLoc = player.getLocation().clone();
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, cachedCountdownSeconds);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> {
            if (!player.isOnline()) {
                activeTeleports.remove(player.getUniqueId());
                return;
            }
            activeTeleports.remove(player.getUniqueId());
            player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                SoundUtil.play(player, plugin.getShardshopConfig(), "teleport-success");
                plugin.getAfkZoneService().refresh(player);
            }));
        });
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
                FileConfiguration config = plugin.getShardshopConfig();
                MessageUtil.sendFeature(player, config, "countdown",
                        "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, config);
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
