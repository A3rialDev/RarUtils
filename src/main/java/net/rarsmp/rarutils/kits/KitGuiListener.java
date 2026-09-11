package net.rarsmp.rarutils.kits;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class KitGuiListener implements Listener {

    private final RarUtils plugin;

    public KitGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        InventoryHolder holder = event.getInventory().getHolder();

        if (holder instanceof KitGuiHolder) {
            event.setCancelled(true);
            handleKitList(player, event.getSlot(), event.getClick());
        } else if (holder instanceof KitPreviewHolder) {
            event.setCancelled(true);
            if (event.getSlot() == plugin.getKitGuiService().previewBackSlot()) {
                plugin.getKitGuiService().openKitList(player);
            }
        } else if (holder instanceof KitEditHolder editHolder) {
            // Allow dragging items in the edit GUI (do not cancel normal clicks)
            // but block shift-clicking out of inventory to prevent duping
            if (event.getClick().isShiftClick() && event.getClickedInventory() == event.getInventory()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof KitGuiHolder || holder instanceof KitPreviewHolder) {
            event.setCancelled(true);
        }
        // KitEditHolder allows drag-and-drop freely
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof KitEditHolder editHolder)) return;

        String kitId = editHolder.getKitId();
        Kit kit = plugin.getKitService().getKit(kitId);
        if (kit == null) return;

        Inventory inv = event.getInventory();
        Map<Integer, ItemStack> newItems = new HashMap<>();
        for (int slot = 0; slot < inv.getSize(); slot++) {
            ItemStack item = inv.getItem(slot);
            if (item != null && !item.getType().isAir()) {
                newItems.put(slot, item.clone());
            }
        }
        kit.setItems(newItems);
        plugin.getKitService().save();
        player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aKit &f" + kit.getDisplayName() + " &asaved!"));
    }

    private void handleKitList(Player player, int slot, ClickType click) {
        int[] kitSlots = {11, 12, 13, 14, 15};
        int kitIndex = -1;
        for (int i = 0; i < kitSlots.length; i++) {
            if (kitSlots[i] == slot) { kitIndex = i; break; }
        }
        if (kitIndex < 0) return;

        List<Kit> kits = new ArrayList<>(plugin.getKitService().getKits());
        if (kitIndex >= kits.size()) return;
        Kit kit = kits.get(kitIndex);

        if (click.isRightClick()) {
            plugin.getKitGuiService().openPreview(player, kit.getId());
            return;
        }

        if (click.isLeftClick()) {
            if (!plugin.getKitService().hasKitPermission(player, kit.getId())) {
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
                player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&#FF5555You do not have permission for this kit."));
                refreshKitIcon(player, kitSlots[kitIndex], kit, kitIndex);
                return;
            }

            KitService.ClaimResult result = plugin.getKitService().claim(player, kit.getId());
            switch (result.getType()) {
                case SUCCESS -> {
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.2f);
                    player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&aYou claimed the &f" + kit.getDisplayName() + " &akit!"));
                    player.closeInventory();
                }
                case INVENTORY_FULL -> {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
                    player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&#FF0000Your inventory is full!"));
                }
                case ON_COOLDOWN -> {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
                    player.sendMessage(TextUtil.parse(KitGuiService.prefix()
                            + "&#FF0000Kit on cooldown! &7Wait &#FFFFFF"
                            + KitGuiService.formatTime(result.getRemainingMs()) + "&7."));
                    refreshKitIcon(player, kitSlots[kitIndex], kit, kitIndex);
                }
                case NO_PERMISSION -> {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
                    player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&#FF5555You do not have permission for this kit."));
                }
                case EMPTY ->
                    player.sendMessage(TextUtil.parse(KitGuiService.prefix() + "&#FF0000This kit has no items."));
                default -> {}
            }
        }
    }

    private void refreshKitIcon(Player player, int slot, Kit kit, int kitIndex) {
        Inventory openInv = player.getOpenInventory().getTopInventory();
        if (openInv.getHolder() instanceof KitGuiHolder) {
            openInv.setItem(slot, plugin.getKitGuiService().buildKitIcon(player, kit, kitIndex));
        }
    }
}
