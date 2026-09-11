package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class RtpSusListener implements Listener {

    private final RtpSusTracker tracker;

    public RtpSusListener(RarUtils plugin, RtpSusTracker tracker) {
        this.tracker = tracker;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        tracker.onJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        tracker.onQuit(event.getPlayer());
    }
}
