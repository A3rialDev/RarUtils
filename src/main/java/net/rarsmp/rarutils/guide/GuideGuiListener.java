package net.rarsmp.rarutils.guide;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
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
        if (!(event.getInventory().getHolder() instanceof GuideHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        event.setCancelled(true);
        FileConfiguration config = plugin.getGuideConfig();
        int slot = event.getSlot();
        int prevSlot = config.getInt("gui.prev-slot", 39);
        int nextSlot = config.getInt("gui.next-slot", 41);

        SoundUtil.play(player, config, "ui-click");

        if (slot == prevSlot && holder.page() > 1) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getGuideGuiService().open(player, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && holder.page() < plugin.getGuideGuiService().totalPages()) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getGuideGuiService().open(player, holder.page() + 1);
            return;
        }

        if (!plugin.getGuideGuiService().isGuideItemSlot(holder.page(), slot)) {
            return;
        }

        String command = plugin.getGuideGuiService().commandForSlot(holder.page(), slot);
        if (command == null || command.isBlank()) {
            return;
        }

        String trimmed = command.startsWith("/") ? command.substring(1) : command;
        player.closeInventory();
        Bukkit.getScheduler().runTask(plugin, () -> player.performCommand(trimmed));
    }
}
