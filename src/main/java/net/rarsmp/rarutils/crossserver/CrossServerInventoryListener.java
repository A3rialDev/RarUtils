package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CrossServerInventoryListener implements Listener {

    private final RarUtils plugin;

    public CrossServerInventoryListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getDatabaseService().isCrossServerEnabled()) return;
        CrossServerInventoryService service = plugin.getCrossServerInventoryService();
        if (service == null || !service.isConnected()) return;
        service.restorePlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getDatabaseService().isCrossServerEnabled()) return;
        CrossServerInventoryService service = plugin.getCrossServerInventoryService();
        if (service == null || !service.isConnected()) return;
        service.savePlayer(event.getPlayer());
    }
}
