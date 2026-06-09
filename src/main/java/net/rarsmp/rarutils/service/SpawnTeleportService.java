package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.spawn.SpawnPoint;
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

public final class SpawnTeleportService {

    private static final double NEARBY_RADIUS = 64.0;

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();

    public SpawnTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public List<String> getSpawnPointIds() {
        FileConfiguration config = plugin.getSpawnConfig();
        var points = config.getConfigurationSection("points");
        if (points != null && !points.getKeys(false).isEmpty()) {
            return List.copyOf(points.getKeys(false));
        }
        return config.getStringList("gui.pages");
    }

    public boolean isValidPoint(String pointId) {
        SpawnPoint point = SpawnPoint.fromConfig(plugin.getSpawnConfig(), pointId);
        return point != null && point.enabled();
    }

    public void teleportToPoint(Player player, String pointId) {
        FileConfiguration config = plugin.getSpawnConfig();
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (plugin.getSpawnCooldownService().isOnCooldown(player)) {
            int remaining = plugin.getSpawnCooldownService().getRemainingSeconds(player);
            MessageUtil.sendFeature(player, config, "cooldown", "{seconds}", String.valueOf(remaining));
            return;
        }

        SpawnPoint point = SpawnPoint.fromConfig(config, pointId);
        if (point == null || !point.enabled()) {
            return;
        }
        if (point.isFull(NEARBY_RADIUS)) {
            MessageUtil.sendFeature(player, config, "spawn-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }
        beginTeleport(player, point.location());
    }

    public void teleportRandom(Player player) {
        FileConfiguration config = plugin.getSpawnConfig();
        List<String> pages = config.getStringList("gui.pages");
        List<String> available = pages.stream()
                .map(id -> SpawnPoint.fromConfig(config, id))
                .filter(point -> point != null && point.enabled() && !point.isFull(NEARBY_RADIUS))
                .map(SpawnPoint::id)
                .toList();
        if (available.isEmpty()) {
            MessageUtil.sendFeature(player, config, "spawn-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }
        String chosen = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        teleportToPoint(player, chosen);
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getSpawnConfig(), "teleport-cancel");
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

    private void beginTeleport(Player player, Location destination) {
        Location startLoc = player.getLocation().clone();
        int countdownSeconds = Math.max(1, plugin.getSpawnConfig().getInt("teleport.countdown", 5));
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
                plugin.getSpawnCooldownService().applyCooldown(player);
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "success");
                SoundUtil.play(player, plugin.getSpawnConfig(), "teleport-success");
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
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "countdown", "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, plugin.getSpawnConfig());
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
