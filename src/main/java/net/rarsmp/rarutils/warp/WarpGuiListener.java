package net.rarsmp.rarutils.warp;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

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
        if (!(event.getInventory().getHolder() instanceof WarpHolder)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) {
            return;
        }

        String warpName = clicked.getItemMeta().getPersistentDataContainer()
                .get(plugin.getWarpGuiService().getWarpItemKey(), PersistentDataType.STRING);
        if (warpName == null) {
            return;
        }

        SoundUtil.play(player, plugin.getWarpsConfig(), "gui-click");
        plugin.getWarpService().getWarp(warpName).ifPresent(warp -> {
            player.closeInventory();
            plugin.getWarpTeleportService().beginTeleport(player, warp);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getWarpTeleportService().cancelTeleport(event.getPlayer(), false);
    }
}
