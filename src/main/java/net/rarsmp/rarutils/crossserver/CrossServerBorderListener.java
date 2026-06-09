package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

public final class CrossServerBorderListener implements Listener {

    private final RarUtils plugin;

    public CrossServerBorderListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        CrossServerService service = plugin.getCrossServerService();
        if (service == null || !service.isBorderEnabled()) {
            return;
        }
        if (event.getTo() == null) {
            return;
        }
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        CrossServerService.BorderSettings border = service.borderSettings();
        var direction = service.crossedDirection(event.getTo(), border);
        if (direction.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        service.handleBorderCross(event.getPlayer(), direction.get());
    }
}
