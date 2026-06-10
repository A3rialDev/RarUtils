package net.rarsmp.rarutils.guide;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class GuideGuiListener implements Listener {

    private final RarUtils plugin;

    public GuideGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuideHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        event.setCancelled(true);
        if (!plugin.getGuideGuiService().isGuideItemSlot(event.getSlot())) {
            return;
        }

        SoundUtil.play(player, plugin.getGuideConfig(), "ui-click");

        String command = plugin.getGuideGuiService().commandForSlot(event.getSlot());
        if (command == null || command.isBlank()) {
            return;
        }

        String trimmed = command.startsWith("/") ? command.substring(1) : command;
        player.closeInventory();
        Bukkit.getScheduler().runTask(plugin, () -> player.performCommand(trimmed));
    }
}
