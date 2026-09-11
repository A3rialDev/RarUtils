package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class PortalZoneSettingsListener implements Listener {

    private final RarUtils plugin;

    public PortalZoneSettingsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof PortalZoneHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        PortalZoneSettingsGuiService gui = plugin.getPortalZoneSettingsGuiService();
        PortalZoneService service = plugin.getPortalZoneService();
        if (gui == null || service == null) {
            return;
        }

        FileConfiguration config = plugin.getPortalZonesConfig();
        int slot = event.getSlot();
        String action = gui.actionForSlot(slot);
        if (action == null || !GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if ("close".equals(action)) {
            player.closeInventory();
            return;
        }

        if ("countdown".equals(action)) {
            service.toggleCountdown(holder.zoneId());
            gui.open(player, holder.zoneId());
        }
    }
}
