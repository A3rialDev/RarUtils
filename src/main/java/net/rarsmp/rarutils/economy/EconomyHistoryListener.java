package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class EconomyHistoryListener implements Listener {

    private final RarUtils plugin;

    public EconomyHistoryListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof EconomyHistoryHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getEconomyHistoryConfig();
        int slot = event.getRawSlot();
        if (slot == config.getInt("gui.controls.previous-page.slot", 45) && holder.page > 0) {
            SoundUtil.play(player, config, "sounds.page-turn");
            plugin.getEconomyHistoryGuiService().open(player, holder.targetUuid, holder.targetName, holder.page - 1);
            return;
        }
        if (slot == config.getInt("gui.controls.next-page.slot", 53)) {
            SoundUtil.play(player, config, "sounds.page-turn");
            plugin.getEconomyHistoryGuiService().open(player, holder.targetUuid, holder.targetName, holder.page + 1);
            return;
        }
        if (slot == config.getInt("gui.controls.refresh.slot", 49)) {
            SoundUtil.play(player, config, "sounds.ui-click");
            plugin.getEconomyHistoryGuiService().open(player, holder.targetUuid, holder.targetName, holder.page);
        }
    }
}
