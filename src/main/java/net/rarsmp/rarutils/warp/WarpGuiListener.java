package net.rarsmp.rarutils.warp;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

public final class WarpGuiListener implements Listener {

    private final RarUtils plugin;

    public WarpGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof WarpHolder holder)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        WarpGuiService gui = plugin.getWarpGuiService();
        if (gui == null) {
            return;
        }

        int slot = event.getSlot();
        SoundUtil.play(player, plugin.getWarpsConfig(), "gui-click");

        if (holder.getType() == WarpHolder.GuiType.CONFIRM_DELETE) {
            handleConfirmClick(player, holder, slot, gui);
            return;
        }

        if (slot == gui.closeSlot()) {
            player.closeInventory();
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) {
            return;
        }

        String warpName = clicked.getItemMeta().getPersistentDataContainer()
                .get(gui.getWarpItemKey(), PersistentDataType.STRING);
        if (warpName == null) {
            return;
        }

        if (holder.isDeleteMode() && player.hasPermission("rarutils.warp.delete")) {
            gui.openConfirmDelete(player, warpName);
            return;
        }

        plugin.getWarpService().getWarp(warpName).ifPresent(warp -> {
            player.closeInventory();
            plugin.getWarpTeleportService().beginTeleport(player, warp);
        });
    }

    private void handleConfirmClick(Player player, WarpHolder holder, int slot, WarpGuiService gui) {
        String warpName = holder.getPendingDelete();
        if (warpName == null) {
            gui.openMain(player, false);
            return;
        }
        if (slot == gui.confirmNoSlot()) {
            gui.openMain(player, false);
            return;
        }
        if (slot != gui.confirmYesSlot() || !player.hasPermission("rarutils.warp.delete")) {
            return;
        }
        if (plugin.getWarpService().getWarp(warpName).isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-not-found", "{warp}", warpName);
            gui.openMain(player, false);
            return;
        }
        plugin.getWarpService().deleteWarp(warpName).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-deleted", "{warp}", warpName);
                    gui.openMain(player, false);
                }));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getWarpTeleportService().cancelTeleport(event.getPlayer(), false);
    }
}
