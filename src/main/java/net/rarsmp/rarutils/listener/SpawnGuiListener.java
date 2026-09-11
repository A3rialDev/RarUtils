package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.spawn.SpawnHolder;
import net.rarsmp.rarutils.spawn.SpawnPoint;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class SpawnGuiListener implements Listener {

    private static final double NEARBY_RADIUS = 64.0;

    private final RarUtils plugin;

    public SpawnGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof SpawnHolder holder)) {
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

        FileConfiguration config = plugin.getSpawnConfig();
        int slot = event.getSlot();
        int previousSlot = plugin.getSpawnGuiService().controlSlot("previous-page", 48);
        int randomSlot = plugin.getSpawnGuiService().controlSlot("random-spawn", 49);
        int nextSlot = plugin.getSpawnGuiService().controlSlot("next-page", 50);
        int mainSlot = plugin.getSpawnGuiService().mainSlot();
        String pointId = plugin.getSpawnGuiService().pointIdForPage(holder.page());

        if (slot == previousSlot && holder.page() > 0) {
            plugin.getSpawnGuiService().open(player, holder.page() - 1);
            return;
        }

        int totalPages = config.getStringList("gui.pages").size();
        if (slot == nextSlot && holder.page() + 1 < Math.max(1, totalPages)) {
            plugin.getSpawnGuiService().open(player, holder.page() + 1);
            return;
        }

        if (slot == randomSlot) {
            player.closeInventory();
            plugin.getSpawnTeleportService().teleportRandom(player);
            return;
        }

        if (slot != mainSlot || pointId == null) {
            return;
        }

        SpawnPoint point = SpawnPoint.fromConfig(config, pointId);
        if (point == null || !point.enabled()) {
            return;
        }
        if (point.isFull(NEARBY_RADIUS)) {
            MessageUtil.sendFeature(player, config, "spawn-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }

        player.closeInventory();
        plugin.getSpawnTeleportService().teleportToPoint(player, pointId);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof SpawnHolder && event.getPlayer() instanceof Player player) {
            plugin.getSpawnGuiService().stopTracking(player);
        }
    }
}
