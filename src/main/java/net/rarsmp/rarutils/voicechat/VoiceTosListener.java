package net.rarsmp.rarutils.voicechat;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class VoiceTosListener implements Listener {

    private final RarUtils plugin;
    private final VoiceTosService tosService;

    public VoiceTosListener(RarUtils plugin, VoiceTosService tosService) {
        this.plugin = plugin;
        this.tosService = tosService;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof VoiceTosHolder)) {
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

        int slot = event.getSlot();
        SoundUtil.play(player, plugin.getVoiceModerationConfig(), "ui-click");

        if (slot == tosService.confirmSlot()) {
            tosService.markClosingForChoice(player.getUniqueId());
            player.closeInventory();
            tosService.accept(player);
            return;
        }
        if (slot == tosService.declineSlot()) {
            tosService.markClosingForChoice(player.getUniqueId());
            player.closeInventory();
            tosService.decline(player);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof VoiceTosHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> tosService.handleClosedWithoutChoice(player));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        tosService.clearPending(event.getPlayer().getUniqueId());
    }
}
