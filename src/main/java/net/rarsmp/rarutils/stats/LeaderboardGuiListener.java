package net.rarsmp.rarutils.stats;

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
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class LeaderboardGuiListener implements Listener {

    private final RarUtils plugin;

    public LeaderboardGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof LeaderboardHolder leaderboardHolder)) {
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

        LeaderboardGuiService gui = plugin.getLeaderboardGuiService();
        if (gui == null) {
            return;
        }

        FileConfiguration config = plugin.getLeaderboardsConfig();

        if (leaderboardHolder.view() == LeaderboardHolder.View.MAIN) {
            for (LeaderboardType type : LeaderboardType.values()) {
                if (type.menuSlot() != rawSlot) {
                    continue;
                }
                SoundUtil.play(player, config, "ui-click");
                gui.markNavigating(player);
                Bukkit.getScheduler().runTask(plugin, () -> gui.openCategory(player, type, 0, ""));
                return;
            }
            return;
        }

        if (rawSlot == gui.searchSlot()) {
            SoundUtil.play(player, config, "ui-click");
            plugin.getSignSearchService().openLeaderboardSearch(player, leaderboardHolder);
            return;
        }

        if (rawSlot == gui.refreshSlot()) {
            SoundUtil.play(player, config, "ui-click");
            plugin.getPlayerStatsService().invalidateLeaderboards();
            gui.markNavigating(player);
            Bukkit.getScheduler().runTask(plugin, () -> gui.openCategory(
                    player,
                    leaderboardHolder.type(),
                    leaderboardHolder.page(),
                    leaderboardHolder.searchQuery()));
            return;
        }

        if (rawSlot == gui.prevSlot() && leaderboardHolder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            Bukkit.getScheduler().runTask(plugin, () -> gui.openCategory(
                    player,
                    leaderboardHolder.type(),
                    leaderboardHolder.page() - 1,
                    leaderboardHolder.searchQuery()));
            return;
        }

        if (rawSlot == gui.nextSlot()) {
            int perPage = gui.entrySlotsPerPage();
            int size = plugin.getPlayerStatsService().leaderboardCache()
                    .search(leaderboardHolder.type(), leaderboardHolder.searchQuery()).size();
            int pages = Math.max(1, (size + perPage - 1) / perPage);
            if (leaderboardHolder.page() + 1 < pages) {
                SoundUtil.play(player, config, "page-turn");
                gui.markNavigating(player);
                Bukkit.getScheduler().runTask(plugin, () -> gui.openCategory(
                        player,
                        leaderboardHolder.type(),
                        leaderboardHolder.page() + 1,
                        leaderboardHolder.searchQuery()));
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof LeaderboardHolder holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        LeaderboardGuiService gui = plugin.getLeaderboardGuiService();
        if (gui == null) {
            return;
        }
        if (gui.consumeNavigating(player)) {
            return;
        }
        if (holder.view() != LeaderboardHolder.View.CATEGORY) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (holder.page() > 0) {
                gui.openCategory(player, holder.type(), holder.page() - 1, holder.searchQuery());
            } else {
                gui.openMain(player);
            }
        });
    }
}
