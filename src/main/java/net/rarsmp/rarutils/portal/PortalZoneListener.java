package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class PortalZoneListener implements Listener {

    private final RarUtils plugin;

    public PortalZoneListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onWand(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack item = event.getItem();
        PortalZoneService service = plugin.getPortalZoneService();
        if (service == null || !service.isWand(item)) {
            return;
        }
        if (!event.getPlayer().hasPermission("rarutils.portal.admin")) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && event.getClickedBlock() != null) {
            service.setPos1(event.getPlayer(), event.getClickedBlock().getLocation());
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
            service.setPos2(event.getPlayer(), event.getClickedBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        PortalZoneService service = plugin.getPortalZoneService();
        PortalZoneTeleportService teleport = plugin.getPortalZoneTeleportService();
        if (service == null || teleport == null) {
            return;
        }

        Player player = event.getPlayer();
        PortalZone fromZone = service.zoneAt(event.getFrom());
        PortalZone toZone = service.zoneAt(event.getTo());

        if (fromZone != null && (toZone == null || !fromZone.id().equalsIgnoreCase(toZone.id()))) {
            teleport.handleLeave(player);
        }
        if (toZone != null && (fromZone == null || !fromZone.id().equalsIgnoreCase(toZone.id()))) {
            teleport.handleEnter(player, toZone);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        PortalZoneService service = plugin.getPortalZoneService();
        if (service == null) {
            return;
        }
        if (service.zoneAt(event.getFrom()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PortalZoneTeleportService teleport = plugin.getPortalZoneTeleportService();
        if (teleport != null) {
            teleport.handleLeave(event.getPlayer());
        }
    }
}
