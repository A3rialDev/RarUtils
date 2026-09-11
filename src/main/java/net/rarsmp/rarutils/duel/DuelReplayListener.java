package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

public final class DuelReplayListener implements Listener {

    private final RarUtils plugin;

    public DuelReplayListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DuelReplayHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (GuiUtil.isBlankFiller(clicked)) {
            return;
        }
        DuelReplayPlaybackService playback = plugin.getDuelReplayPlaybackService();
        if (playback != null && playback.handleClick(player, event.getSlot())) {
            SoundUtil.play(player, plugin.getDuelConfig(), "ui-click");
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof DuelReplayHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (plugin.getDuelReplayPlaybackService() != null) {
            plugin.getDuelReplayPlaybackService().stop(player);
        }
    }
}
