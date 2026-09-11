package net.rarsmp.rarutils.crossserver;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.UUID;

public final class CrossServerJoinListener implements Listener {

    private final RarUtils plugin;

    public CrossServerJoinListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSpawnLocation(AsyncPlayerSpawnLocationEvent event) {
        CrossServerRtpService rtpService = plugin.getCrossServerRtpService();
        if (rtpService == null) {
            return;
        }
        UUID uuid = event.getConnection().getProfile().getId();
        if (uuid == null) {
            return;
        }
        Location prepared = rtpService.consumePreparedSpawn(uuid);
        if (prepared != null) {
            event.setSpawnLocation(prepared);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoinRtp(PlayerJoinEvent event) {
        CrossServerRtpService rtpService = plugin.getCrossServerRtpService();
        if (rtpService != null) {
            rtpService.handleJoin(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinBorder(PlayerJoinEvent event) {
        CrossServerService service = plugin.getCrossServerService();
        if (service == null) {
            return;
        }

        CrossServerLimboService limbo = plugin.getCrossServerLimboService();
        if (limbo != null) {
            limbo.handleLimboJoin(event.getPlayer());
        }

        service.getRepository().takeLimboReturn(event.getPlayer().getUniqueId()).thenAccept(limboReturn -> {
            if (limboReturn.isPresent()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!event.getPlayer().isOnline()) {
                        return;
                    }
                    CrossServerLimboService limboService = plugin.getCrossServerLimboService();
                    if (limboService != null) {
                        Location location = limboService.resolveReturnLocation(limboReturn.get());
                        if (location != null) {
                            event.getPlayer().teleportAsync(location);
                        }
                    }
                    service.notifyOpJoin(event.getPlayer());
                });
                return;
            }
            service.getRepository().takePendingTransfer(event.getPlayer().getUniqueId()).thenAccept(pending ->
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!event.getPlayer().isOnline() || pending.isEmpty()) {
                            service.notifyOpJoin(event.getPlayer());
                            return;
                        }
                        var arrival = service.resolveArrival(pending.get(), service.borderSettings());
                        if (arrival != null) {
                            event.getPlayer().teleportAsync(arrival);
                        }
                        service.notifyOpJoin(event.getPlayer());
                    }));
        });
    }
}
