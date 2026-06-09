package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class DevModeListener implements Listener {

    private final RarUtils plugin;

    public DevModeListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getDevModeService() == null) {
            return;
        }
        plugin.getDevModeService().remove(event.getPlayer());
    }
}
