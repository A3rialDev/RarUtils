package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class CrossServerJoinListener implements Listener {

    private final RarUtils plugin;

    public CrossServerJoinListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        CrossServerService service = plugin.getCrossServerService();
        if (service == null) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!event.getPlayer().isOnline()) {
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
                            event.getPlayer().teleport(arrival);
                        }
                        service.notifyOpJoin(event.getPlayer());
                    }));
        }, 5L);
    }
}
