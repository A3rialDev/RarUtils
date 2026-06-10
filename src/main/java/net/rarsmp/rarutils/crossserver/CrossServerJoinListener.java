package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.spigotmc.event.player.PlayerSpawnLocationEvent;

public final class CrossServerJoinListener implements Listener {

    private final RarUtils plugin;

    public CrossServerJoinListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSpawnLocation(PlayerSpawnLocationEvent event) {
        CrossServerRtpService rtpService = plugin.getCrossServerRtpService();
        if (rtpService == null) {
            return;
        }
        Location prepared = rtpService.consumePreparedSpawn(event.getPlayer().getUniqueId());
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
    }
}
