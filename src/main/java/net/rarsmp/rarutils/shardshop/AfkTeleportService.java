package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AfkTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();
    private final Map<UUID, Location> returnLocations = new HashMap<>();

    public AfkTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public List<String> getPointIds() {
        FileConfiguration config = plugin.getShardshopConfig();
        var points = config.getConfigurationSection("points");
        if (points != null && !points.getKeys(false).isEmpty()) {
            return List.copyOf(points.getKeys(false));
        }
        return config.getStringList("gui.pages");
    }

    public boolean isValidPoint(String pointId) {
        return AfkPoint.fromConfig(plugin.getShardshopConfig(), pointId) != null;
    }

    public boolean hasEnabledPoints() {
        return getPointIds().stream().anyMatch(id -> {
            AfkPoint point = AfkPoint.fromConfig(plugin.getShardshopConfig(), id);
            return point != null && point.enabled();
        });
    }

    public boolean isInAfkZone(Player player) {
        return plugin.getAfkZoneService().isInAfkZone(player);
    }

    public void teleport(Player player) {
        if (isInAfkZone(player)) {
            leaveAfk(player);
            return;
        }
        FileConfiguration config = plugin.getShardshopConfig();
        List<String> pages = config.getStringList("gui.pages");
        List<String> available = pages.stream()
                .filter(this::isValidPoint)
                .map(id -> AfkPoint.fromConfig(config, id))
                .filter(point -> point != null && point.enabled() && !point.isFull(plugin))
                .map(AfkPoint::id)
                .toList();
        if (available.isEmpty()) {
            Location worldSpawn = plugin.getAfkZoneService().worldTeleportLocation();
            if (worldSpawn != null) {
                returnLocations.put(player.getUniqueId(), player.getLocation().clone());
                beginTeleport(player, worldSpawn, true);
                return;
            }
            MessageUtil.sendFeature(player, config, "afk-no-spawns");
            return;
        }
        String chosen = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        teleportToPoint(player, chosen);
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

        AfkPoint point = AfkPoint.fromConfig(config, pointId);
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
            var spawn = Bukkit.getWorlds().getFirst().getSpawnLocation();
            destination = spawn;
        }
        beginTeleport(player, destination, false);
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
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
        for (UUID uuid : activeTeleports.keySet().toArray(UUID[]::new)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                cancelTeleport(player, false);
            }
        }
        activeTeleports.clear();
    }

    private void beginTeleport(Player player, Location destination, boolean toAfk) {
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            FileConfiguration config = plugin.getShardshopConfig();
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        Location startLoc = player.getLocation().clone();
        int countdownSeconds = Math.max(1, plugin.getShardshopConfig().getInt("teleport.countdown", 5));
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds);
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
                FileConfiguration config = plugin.getShardshopConfig();
                MessageUtil.sendFeature(player, config, toAfk ? "success-to-afk" : "success-from-afk");
                SoundUtil.play(player, config, "teleport-success");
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
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "countdown",
                        "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, plugin.getShardshopConfig());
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
