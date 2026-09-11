package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.util.GuiUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;

public final class GuiProtectionListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!GuiUtil.hasPluginGuiOpen(player)) {
            return;
        }
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (GuiUtil.allowsBottomInventoryInteraction(holder, player)
                && isBottomInventoryInteraction(event)) {
            return;
        }
        if (!GuiUtil.shouldBlockInventoryInteraction(event)) {
            return;
        }
        event.setCancelled(true);
    }

    private static boolean isBottomInventoryInteraction(InventoryClickEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        if (event.getRawSlot() >= topSize) {
            return true;
        }
        return event.getClickedInventory() != null
                && event.getClickedInventory() == event.getView().getBottomInventory();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onViewOnlyMenuInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!GuiUtil.allowsBottomInventoryInteraction(holder, player)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        int rawSlot = event.getRawSlot();
        if (rawSlot >= 0 && rawSlot < topSize) {
            return;
        }
        if (GuiUtil.shouldBlockInventoryInteraction(event)) {
            return;
        }
        GuiUtil.markViewOnlyMenuInteraction(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onViewOnlyMenuInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!GuiUtil.allowsBottomInventoryInteraction(holder, player)) {
            return;
        }
        if (GuiUtil.dragsIntoTopInventory(event)) {
            return;
        }
        GuiUtil.markViewOnlyMenuInteraction(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!GuiUtil.hasPluginGuiOpen(player)) {
            return;
        }
        if (!GuiUtil.shouldBlockInventoryDrag(event)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (!GuiUtil.hasPluginGuiOpen(event.getPlayer())) {
            return;
        }
        InventoryHolder holder = event.getPlayer().getOpenInventory().getTopInventory().getHolder();
        if (GuiUtil.allowsBottomInventoryInteraction(holder, event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onOffhandClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!GuiUtil.hasPluginGuiOpen(player)) {
            return;
        }
        if (!targetsProtectedTopSlot(event)) {
            return;
        }
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (GuiUtil.allowsBottomInventoryInteraction(holder, player)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!GuiUtil.hasPluginGuiOpen(player)) {
            return;
        }
        if (GuiUtil.allowsBottomInventoryInteraction(
                player.getOpenInventory().getTopInventory().getHolder(), player)) {
            return;
        }
        event.setCancelled(true);
    }

    /** Hotbar/offhand actions that target a protected top-menu slot (not normal player-inventory clicks). */
    private static boolean targetsProtectedTopSlot(InventoryClickEvent event) {
        if (event.getClick() == ClickType.SWAP_OFFHAND) {
            return true;
        }
        InventoryView view = event.getView();
        if (event.getClickedInventory() != null
                && event.getClickedInventory().equals(view.getBottomInventory())
                && event.getSlot() == 40) {
            return true;
        }
        int topSize = view.getTopInventory().getSize();
        int rawSlot = event.getRawSlot();
        if (rawSlot >= 0 && rawSlot < topSize) {
            InventoryAction action = event.getAction();
            return action == InventoryAction.HOTBAR_SWAP
                    || action == InventoryAction.HOTBAR_MOVE_AND_READD;
        }
        return false;
    }
}
