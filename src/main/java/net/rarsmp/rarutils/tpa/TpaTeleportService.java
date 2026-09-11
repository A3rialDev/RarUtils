package net.rarsmp.rarutils.tpa;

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

public final class TpaTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();

    public TpaTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void startCountdown(Player movingPlayer, TpaRequest request) {
        FileConfiguration config = plugin.getTpaConfig();
        UUID uuid = movingPlayer.getUniqueId();
        if (plugin.getTeleportLockService().isTeleporting(movingPlayer)) {
            MessageUtil.sendFeature(movingPlayer, config, "already-teleporting");
            SoundUtil.play(movingPlayer, config, "already-teleporting");
            return;
        }
        if (TeleportMovement.isFalling(movingPlayer)) {
            return;
        }

        Location startLoc = movingPlayer.getLocation().clone();
        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, movingPlayer)) {
            executeTeleport(request);
            return;
        }
        int countdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
        ActiveTeleport active = new ActiveTeleport(uuid, startLoc, request, countdownSeconds);
        activeTeleports.put(uuid, active);
        active.beginCountdown(() -> executeTeleport(request));
    }

    private void executeTeleport(TpaRequest request) {
        FileConfiguration config = plugin.getTpaConfig();
        if (request.getType() == TpaType.TPA) {
            Player sender = Bukkit.getPlayer(request.getSenderUuid());
            Player receiver = Bukkit.getPlayer(request.getReceiverUuid());
            if (sender != null && receiver != null) {
                sender.teleportAsync(receiver.getLocation()).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (sender.isOnline()) {
                        MessageUtil.sendFeature(sender, config, "teleport-success");
                        SoundUtil.play(sender, config, "teleport-success");
                        if (plugin.getToastService() != null) {
                            plugin.getToastService().handleEvent(sender, "tpa-success");
                        }
                    }
                }));
            }
        } else {
            Player sender = Bukkit.getPlayer(request.getSenderUuid());
            Player receiver = Bukkit.getPlayer(request.getReceiverUuid());
            if (sender != null && receiver != null) {
                receiver.teleportAsync(sender.getLocation()).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (receiver.isOnline()) {
                        MessageUtil.sendFeature(receiver, config, "teleport-success");
                        SoundUtil.play(receiver, config, "teleport-success");
                        if (plugin.getToastService() != null) {
                            plugin.getToastService().handleEvent(receiver, "tpa-success");
                        }
                    }
                }));
            }
        }
    }

    public void cancelTeleport(Player player, boolean notifyMoved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (notifyMoved) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "teleport-cancelled-movement");
            SoundUtil.play(player, plugin.getTpaConfig(), "teleport-cancel");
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
                    SoundUtil.play(player, plugin.getTpaConfig(), "teleport-cancel");
                }
            }
        }
        activeTeleports.clear();
    }

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private final TpaRequest request;
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, TpaRequest request, int secondsLeft) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.request = request;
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
                    activeTeleports.remove(playerId);
                    completion.run();
                    return;
                }
                MessageUtil.sendFeature(player, plugin.getTpaConfig(), "teleport-countdown",
                        "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, plugin.getTpaConfig());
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
