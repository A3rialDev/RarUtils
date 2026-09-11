package net.rarsmp.rarutils.crate.effects;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class CrateSettingsListener implements Listener {

    private final RarUtils plugin;
    private final CrateSettingsGuiService guiService;

    public CrateSettingsListener(RarUtils plugin, CrateSettingsGuiService guiService) {
        this.plugin = plugin;
        this.guiService = guiService;
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof CrateSettingsHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.hasPermission("rarutils.crates.admin")) {
            player.closeInventory();
            return;
        }
        Integer action = guiService.actionSlot(event.getRawSlot());
        if (action == null) {
            return;
        }
        guiService.handleClick(player, holder.crateId(), action, event.isShiftClick());
    }
}
