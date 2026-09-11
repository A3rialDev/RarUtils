package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class DuelListener implements Listener {

    private final RarUtils plugin;

    public DuelListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        DuelService service = plugin.getDuelService();
        if (service == null || !service.isInDuel(event.getPlayer().getUniqueId())) {
            return;
        }
        service.handleDeath(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        DuelService service = plugin.getDuelService();
        if (service == null) {
            return;
        }
        service.handleQuit(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        DuelService service = plugin.getDuelService();
        if (service == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!service.isCountdownFrozen(player.getUniqueId())) {
            return;
        }
        if (event.getFrom().getX() == event.getTo().getX()
                && event.getFrom().getY() == event.getTo().getY()
                && event.getFrom().getZ() == event.getTo().getZ()) {
            return;
        }
        event.setTo(event.getFrom());
    }
}
