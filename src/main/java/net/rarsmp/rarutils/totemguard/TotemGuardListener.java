package net.rarsmp.rarutils.totemguard;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

public final class TotemGuardListener implements Listener {

    private static final int OFFHAND_RAW_SLOT = 45;

    private final TotemGuardService service;

    public TotemGuardListener(TotemGuardService service) {
        this.service = service;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent event) {
        if (!service.enabled() || !(event.getEntity() instanceof Player player) || event.getHand() == null) {
            return;
        }
        service.onTotemPop(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!service.enabled() || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (isTotem(event.getCurrentItem()) && event.getClick() == ClickType.SWAP_OFFHAND) {
            service.onRetotem(player, false);
            return;
        }
        if (event.getRawSlot() == OFFHAND_RAW_SLOT && isTotem(event.getCursor())) {
            service.onRetotem(player, false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!service.enabled() || !(event.getPlayer() instanceof Player player)) {
            return;
        }
        service.onInventoryClose(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (!service.enabled() || !isTotem(event.getOffHandItem())) {
            return;
        }
        service.onRetotem(event.getPlayer(), true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.clearPlayer(event.getPlayer().getUniqueId());
    }

    private static boolean isTotem(ItemStack item) {
        return item != null && item.getType() == Material.TOTEM_OF_UNDYING;
    }
}
