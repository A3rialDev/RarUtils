package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.VanishService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class VanishListener implements Listener {

    private final VanishService vanishService;

    public VanishListener(RarUtils plugin) {
        this.vanishService = plugin.getVanishService();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        vanishService.handleJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent event) {
        if (!vanishService.isVanished(event.getPlayer())) {
            return;
        }
        event.quitMessage(null);
        vanishService.removeSilently(event.getPlayer());
    }
}
