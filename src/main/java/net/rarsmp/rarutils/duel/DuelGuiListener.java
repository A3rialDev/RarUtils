package net.rarsmp.rarutils.duel;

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

public final class DuelGuiListener implements Listener {

    private final RarUtils plugin;

    public DuelGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DuelHolder holder)) {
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
        SoundUtil.play(player, plugin.getDuelConfig(), "ui-click");
        FileConfiguration config = plugin.getDuelConfig();
        DuelGuiService gui = plugin.getDuelGuiService();
        DuelService service = plugin.getDuelService();
        int slot = event.getSlot();

        if (holder.view() != DuelHolder.View.QUEUE) {
            return;
        }

        int cancelSlot = config.getInt("gui.queue.cancel-slot", 10);
        int confirmSlot = config.getInt("gui.queue.confirm-slot", 16);

        if (slot == cancelSlot) {
            if (service.isQueued(player.getUniqueId())) {
                service.leaveQueue(player);
            }
            player.closeInventory();
            return;
        }

        if (slot == confirmSlot) {
            if (!service.isQueued(player.getUniqueId())) {
                if (service.joinQueue(player)) {
                    player.closeInventory();
                }
            } else {
                MessageUtil.sendFeature(player, plugin.getDuelConfig(), "already-queued");
                SoundUtil.playError(player, plugin.getDuelConfig());
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof DuelHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        DuelGuiService gui = plugin.getDuelGuiService();
        if (gui != null && gui.consumeNavigating(player)) {
            return;
        }
    }
}
