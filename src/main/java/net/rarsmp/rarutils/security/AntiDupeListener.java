package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

public final class AntiDupeListener implements Listener {

    private final RarUtils plugin;

    public AntiDupeListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("anti-dupe.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (SecurityUtil.bypasses(plugin, player)) {
            return;
        }
        if (plugin.getSecurityConfig().getBoolean("anti-dupe.close-inventory-on-quit", true)) {
            player.closeInventory();
        }
        if (plugin.getSecurityConfig().getBoolean("anti-dupe.block-cursor-on-quit", true)) {
            player.setItemOnCursor(null);
        }
        player.updateInventory();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("anti-dupe.enabled", true)) {
            return;
        }
        int delay = plugin.getSecurityConfig().getInt("anti-dupe.sync-inventory-on-join-ticks", 2);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Player player = event.getPlayer();
            if (player.isOnline()) {
                player.updateInventory();
            }
        }, delay);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("anti-dupe.enabled", true)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.isOnline() || player.isDead()) {
            event.setCancelled(true);
            return;
        }
        ItemStack cursor = event.getCursor();
        if (cursor != null && cursor.getAmount() <= 0) {
            event.getView().setCursor(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("anti-dupe.enabled", true)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.isOnline() || player.isDead()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("anti-dupe.enabled", true)) {
            return;
        }
        if (event.getItemDrop().getItemStack().getAmount() <= 0) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!plugin.getSecurityConfig().getBoolean("anti-dupe.enabled", true)) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, player::updateInventory);
    }
}
