package net.rarsmp.rarutils.team;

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
import java.util.Optional;
import java.util.UUID;

public final class TeamTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();

    public TeamTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void beginHomeTeleport(Player player) {
        FileConfiguration config = plugin.getTeamConfig();
        Optional<Team> teamOpt = plugin.getTeamService().getTeamByMember(player.getUniqueId());
        if (teamOpt.isEmpty()) {
            MessageUtil.sendFeature(player, config, "not-in-team");
            return;
        }
        Team team = teamOpt.get();
        if (!team.hasHome()) {
            MessageUtil.sendFeature(player, config, "home-not-set");
            return;
        }
        Location destination = team.home().toLocation();
        if (destination == null) {
            MessageUtil.sendFeature(player, config, "home-world-missing");
            return;
        }
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "fail");
            return;
        }
        if (TeleportMovement.isFalling(player)) {
            MessageUtil.sendFeature(player, config, "falling");
            return;
        }

        Location startLoc = player.getLocation().clone();
        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            finishTeleport(player, destination, team.displayName());
            return;
        }

        int countdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, countdownSeconds);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> finishTeleport(player, destination, team.displayName()));
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getTeamConfig(), "teleport-cancel");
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

    private void finishTeleport(Player player, Location destination, String teamName) {
        activeTeleports.remove(player.getUniqueId());
        if (!player.isOnline()) {
            return;
        }
        player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            MessageUtil.sendFeature(player, plugin.getTeamConfig(), "home-teleported", "{team}", teamName);
            SoundUtil.play(player, plugin.getTeamConfig(), "teleport-success");
        }));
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
                MessageUtil.sendFeature(player, plugin.getTeamConfig(), "countdown",
                        "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, plugin.getTeamConfig());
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
