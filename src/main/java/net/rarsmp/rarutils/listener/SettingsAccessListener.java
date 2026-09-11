package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class SettingsAccessListener implements Listener {

    private final RarUtils plugin;

    public SettingsAccessListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.getDevSettingsService() != null) {
            plugin.getDevSettingsService().enforceAccess(player);
        }
        if (plugin.getAdminSettingsService() != null) {
            plugin.getAdminSettingsService().enforceAccess(player);
        }
    }
}
