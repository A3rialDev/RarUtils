package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ServerStatusMonitorListener implements Listener {

    private final RarUtils plugin;

    public ServerStatusMonitorListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getServerStatusMonitorService() != null) {
            plugin.getServerStatusMonitorService().dismiss(event.getPlayer());
        }
    }
}
