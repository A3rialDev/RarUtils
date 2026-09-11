package net.rarsmp.rarutils.bag;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;

public final class BagListener implements Listener {

    private final RarUtils plugin;
    private final BagGuiService service;

    public BagListener(RarUtils plugin, BagGuiService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof BagHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null
                || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        service.handleClick(player, holder.bagKey(), event.getSlot());
    }

    /** ESC out of a bag clears state; ESC out of a sub-GUI reopens the bag it came from. */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof BagHolder) {
            if (!service.consumeNavigating(player)) {
                service.clear(player);
            }
            return;
        }
        if (service.consumeNavigating(player)) {
            return;
        }
        if (!service.hasReturn(player)) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !service.hasReturn(player)) {
                return;
            }
            // Only bounce back if the player actually closed to nothing (pressed ESC)
            if (player.getOpenInventory().getType() != InventoryType.CRAFTING) {
                return;
            }
            String bagKey = service.consumeReturnBag(player);
            if (bagKey != null) {
                service.open(player, bagKey);
            }
        }, 1L);
    }
}
