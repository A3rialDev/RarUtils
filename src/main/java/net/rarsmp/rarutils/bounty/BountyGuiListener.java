package net.rarsmp.rarutils.bounty;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class BountyGuiListener implements Listener {

    private final RarUtils plugin;

    public BountyGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof BountyHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= topSize) {
            return;
        }
        event.setCancelled(true);
        if (GuiUtil.isEmpty(event.getView().getTopInventory().getItem(rawSlot))) {
            return;
        }

        BountyGuiService gui = plugin.getBountyGuiService();
        if (gui == null) {
            return;
        }
        FileConfiguration config = plugin.getBountiesConfig();
        SoundUtil.play(player, config, "ui-click");

        if (rawSlot == gui.searchSlot()) {
            plugin.getSignSearchService().openBountySearch(player, holder);
            return;
        }
        if (rawSlot == gui.refreshSlot()) {
            plugin.getBountyService().reload();
            gui.markNavigating(player);
            Bukkit.getScheduler().runTask(plugin, () -> gui.open(player, holder.page(), holder.searchQuery()));
            return;
        }
        if (rawSlot == gui.prevSlot() && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            Bukkit.getScheduler().runTask(plugin, () -> gui.open(player, holder.page() - 1, holder.searchQuery()));
            return;
        }
        if (rawSlot == gui.nextSlot()) {
            int perPage = gui.entrySlotsPerPage();
            int size = plugin.getBountyService().search(holder.searchQuery()).size();
            int pages = Math.max(1, (size + perPage - 1) / perPage);
            if (holder.page() + 1 < pages) {
                SoundUtil.play(player, config, "page-turn");
                gui.markNavigating(player);
                Bukkit.getScheduler().runTask(plugin, () -> gui.open(player, holder.page() + 1, holder.searchQuery()));
            }
        }
    }
}
