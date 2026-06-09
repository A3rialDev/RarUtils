package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CrossServerSessionListener implements Listener {

    private final RarUtils plugin;

    public CrossServerSessionListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        CrossServerSessionService sessions = plugin.getCrossServerSessionService();
        if (sessions != null) {
            sessions.claimSession(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        CrossServerSessionService sessions = plugin.getCrossServerSessionService();
        if (sessions != null) {
            sessions.releaseSession(event.getPlayer().getUniqueId());
        }
    }
}
