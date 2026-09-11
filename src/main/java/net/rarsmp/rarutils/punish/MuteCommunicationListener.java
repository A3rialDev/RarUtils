package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.AnvilInventory;

public final class MuteCommunicationListener implements Listener {

    private final RarUtils plugin;
    private final MuteEnforcementService enforcement;

    public MuteCommunicationListener(RarUtils plugin, MuteEnforcementService enforcement) {
        this.plugin = plugin;
        this.enforcement = enforcement;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        Player player = event.getPlayer();
        if (!enforcement.isChatMuted(player)) {
            return;
        }
        event.setCancelled(true);
        enforcement.showChatMuteScreen(player);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onEditBook(PlayerEditBookEvent event) {
        Player player = event.getPlayer();
        if (!enforcement.isChatMuted(player)) {
            return;
        }
        event.setCancelled(true);
        enforcement.showChatMuteScreen(player);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAnvilClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getType() != InventoryType.ANVIL) {
            return;
        }
        if (!enforcement.isChatMuted(player)) {
            return;
        }
        if (event.getClickedInventory() == null
                || event.getClickedInventory().getType() != InventoryType.ANVIL) {
            return;
        }
        int rawSlot = event.getRawSlot();
        if (rawSlot != 2) {
            return;
        }
        if (event.getClick() == ClickType.NUMBER_KEY || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            event.setCancelled(true);
            enforcement.showChatMuteScreen(player);
            return;
        }
        if (event.getClick().isShiftClick() || event.getClick().isKeyboardClick()) {
            event.setCancelled(true);
            enforcement.showChatMuteScreen(player);
            return;
        }
        if (event.getCurrentItem() == null || event.getCurrentItem().getType().isAir()) {
            return;
        }
        if (event.getInventory() instanceof AnvilInventory anvil) {
            String rename = anvil.getRenameText();
            if (rename != null && !rename.isBlank()) {
                event.setCancelled(true);
                enforcement.showChatMuteScreen(player);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        enforcement.clearPlayer(event.getPlayer().getUniqueId());
    }
}
