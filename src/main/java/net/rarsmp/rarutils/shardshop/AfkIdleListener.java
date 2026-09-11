package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class AfkIdleListener implements Listener {

    private final RarUtils plugin;

    public AfkIdleListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (TeleportMovement.isOnlyVerticalOrLook(event)) {
            return;
        }
        AfkIdleService idle = plugin.getAfkIdleService();
        if (idle != null) {
            idle.recordActivity(event.getPlayer());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        AfkIdleService idle = plugin.getAfkIdleService();
        if (idle != null) {
            idle.recordActivity(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        AfkIdleService idle = plugin.getAfkIdleService();
        if (idle != null) {
            idle.clear(event.getPlayer());
        }
    }
}
