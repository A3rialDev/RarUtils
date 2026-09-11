package net.rarsmp.rarutils.crate;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ChatUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Keeps crate keys behaving as keys rather than as whatever material backs them.
 * The default key material is a candle, which would otherwise be placeable.
 */
public final class CrateKeyProtectionListener implements Listener {

    private final RarUtils plugin;

    public CrateKeyProtectionListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    private CrateSystem crates() {
        return plugin.getCrateSystem();
    }

    private boolean isKey(ItemStack item) {
        CrateSystem crates = crates();
        return crates != null && crates.crateIdOfKey(item) != null;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!isKey(event.getItemInHand())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        player.sendActionBar(ChatUtils.colorizeActionBar(
                plugin.getCrateSystem().keyPlaceBlockedMessage()));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (isKey(event.getItem())) {
            event.setCancelled(true);
        }
    }

    /** Stops keys being dropped into furnace/brewing style slots that would consume them. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onInventoryClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (event.getInventory().getType() == InventoryType.CRAFTING
                || event.getInventory().getType() == InventoryType.PLAYER) {
            return;
        }
        InventoryType type = event.getInventory().getType();
        if (type != InventoryType.FURNACE && type != InventoryType.BLAST_FURNACE
                && type != InventoryType.SMOKER && type != InventoryType.BREWING) {
            return;
        }
        if (event.getRawSlot() >= event.getInventory().getSize()) {
            return;
        }
        ItemStack moving = event.getCursor() != null && !event.getCursor().getType().isAir()
                ? event.getCursor()
                : event.getCurrentItem();
        if (isKey(moving)) {
            event.setCancelled(true);
        }
    }

}
