package net.rarsmp.rarutils.home;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.DevSettingsUtil;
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

public final class HomeTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();

    public HomeTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void beginTeleport(Player player, String homeName) {
        beginTeleport(player, player.getUniqueId(), homeName, false);
    }

    public void beginTeleport(Player player, String homeName, boolean instant) {
        beginTeleport(player, player.getUniqueId(), homeName, instant);
    }

    public void beginTeleport(Player player, UUID ownerUuid, String homeName, boolean instant) {
        FileConfiguration config = plugin.getHomesConfig();
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "fail");
            return;
        }
        if (TeleportMovement.isFalling(player)) {
            return;
        }

        Home home = plugin.getHomeService().getHome(ownerUuid, homeName).orElse(null);
        if (home == null) {
            MessageUtil.sendFeature(player, config, "home-not-found");
            return;
        }
        Location destination = home.toLocation();
        if (destination == null) {
            MessageUtil.sendFeature(player, config, "home-not-found");
            return;
        }

        Location startLoc = player.getLocation().clone();
        if (instant || DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            finishTeleport(player, destination, homeName);
            return;
        }

        int countdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, homeName, countdownSeconds);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> finishTeleport(player, destination, homeName));
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getHomesConfig(), "teleport-cancel");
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
                    SoundUtil.play(player, plugin.getHomesConfig(), "teleport-cancel");
                }
            }
        }
        activeTeleports.clear();
    }

    private void finishTeleport(Player player, Location destination, String homeName) {
        activeTeleports.remove(player.getUniqueId());
        if (!player.isOnline()) {
            return;
        }
        player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            FileConfiguration homesConfig = plugin.getHomesConfig();
            String accent = homesConfig.getString("accent", "&#FF8C42");
            MessageUtil.sendFeature(player, homesConfig, "home-teleported", "{name}",
                    HomeNameUtil.forMessage(homeName, accent));
            SoundUtil.play(player, plugin.getHomesConfig(), "teleport-success");
        }));
    }

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private final String homeName;
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, String homeName, int secondsLeft) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.homeName = homeName;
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
                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "countdown",
                        "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, plugin.getHomesConfig());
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
