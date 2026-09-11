package net.rarsmp.rarutils.rtpqueue;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RtpTeleportService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class RtpQueueListener implements Listener {

    private final RarUtils plugin;

    public RtpQueueListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        RtpTeleportService rtp = plugin.getRtpTeleportService();
        if (rtp != null && rtp.isRtpQueueBeamImmune(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        RtpQueueService service = plugin.getRtpQueueService();
        if (service == null || !service.isInMatch(event.getPlayer().getUniqueId())) {
            return;
        }
        service.handleDeath(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        RtpQueueService service = plugin.getRtpQueueService();
        if (service == null) {
            return;
        }
        service.handleQuit(event.getPlayer());
    }
}
