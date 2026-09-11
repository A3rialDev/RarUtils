package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class AfkGuiListener implements Listener {

    private final RarUtils plugin;

    public AfkGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof AfkHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getShardshopConfig();
        int slot = event.getSlot();
        int previousSlot = plugin.getAfkGuiService().controlSlot("previous-page", 48);
        int randomSlot = plugin.getAfkGuiService().controlSlot("random-spawn", 49);
        int nextSlot = plugin.getAfkGuiService().controlSlot("next-page", 50);
        int mainSlot = plugin.getAfkGuiService().mainSlot();
        String pointId = plugin.getAfkGuiService().pointIdForPage(holder.page());

        if (slot == previousSlot && holder.page() > 0) {
            plugin.getAfkGuiService().open(player, holder.page() - 1);
            return;
        }

        int totalPages = config.getStringList("gui.pages").size();
        if (slot == nextSlot && holder.page() + 1 < Math.max(1, totalPages)) {
            plugin.getAfkGuiService().open(player, holder.page() + 1);
            return;
        }

        if (slot == randomSlot) {
            player.closeInventory();
            plugin.getAfkTeleportService().teleport(player);
            return;
        }

        if (slot != mainSlot || pointId == null) {
            return;
        }

        AfkPoint point = AfkPoint.fromConfig(config, pointId);
        if (point == null || !point.enabled()) {
            return;
        }
        if (point.isFull(plugin)) {
            MessageUtil.sendFeature(player, config, "afk-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }

        player.closeInventory();
        plugin.getAfkTeleportService().teleportToPoint(player, pointId);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof AfkHolder && event.getPlayer() instanceof Player player) {
            plugin.getAfkGuiService().stopTracking(player);
        }
    }
}
