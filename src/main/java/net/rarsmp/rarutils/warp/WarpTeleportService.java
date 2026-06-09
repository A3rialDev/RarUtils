package net.rarsmp.rarutils.warp;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class WarpTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();

    public WarpTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void beginTeleport(Player player, Warp warp) {
        FileConfiguration config = plugin.getWarpsConfig();
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (TeleportMovement.isFalling(player)) {
            return;
        }

        Location destination = warp.toLocation();
        if (destination == null) {
            MessageUtil.sendFeature(player, config, "world-missing", "{warp}", warp.getName());
            return;
        }

        Location startLoc = player.getLocation().clone();
        int countdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, warp, countdownSeconds);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> finishTeleport(player, destination, warp.getName()));
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getWarpsConfig(), "teleport-cancel");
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

    private void finishTeleport(Player player, Location destination, String warpName) {
        activeTeleports.remove(player.getUniqueId());
        if (!player.isOnline()) {
            return;
        }
        player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "success", "{warp}", warpName);
            SoundUtil.play(player, plugin.getWarpsConfig(), "teleport-success");
        }));
    }

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private final Warp warp;
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, Warp warp, int secondsLeft) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.warp = warp;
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
                MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "countdown",
                        "{seconds}", String.valueOf(secondsLeft),
                        "{warp}", warp.getName());
                SoundUtil.playCountdownTick(player, plugin.getWarpsConfig());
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
