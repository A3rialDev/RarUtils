package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class StatsGuiListener implements Listener {

    private final RarUtils plugin;

    public StatsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof StatsHolder holder) {
            handleStats(event, holder);
            return;
        }
        if (event.getInventory().getHolder() instanceof LeaderboardHolder holder) {
            handleLeaderboard(event, holder);
        }
    }

    private void handleStats(InventoryClickEvent event, StatsHolder holder) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);
        SoundUtil.play(player, plugin.getStatsConfig(), "ui-click");

        if (event.getSlot() == plugin.getStatsConfig().getInt("gui.leaderboard-slot", 40)) {
            player.closeInventory();
            Bukkit.getScheduler().runTask(plugin, () ->
                    plugin.getLeaderboardGuiService().open(player, LeaderboardType.PLAYER_KILLS, 0));
        }
    }

    private void handleLeaderboard(InventoryClickEvent event, LeaderboardHolder holder) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);
        FileConfiguration config = plugin.getLeaderboardsConfig();
        SoundUtil.play(player, config, "ui-click");

        int slot = event.getSlot();
        if (slot == plugin.getLeaderboardGuiService().refreshSlot()) {
            plugin.getLeaderboardGuiService().open(player, holder.type(), holder.page());
            return;
        }
        if (slot == plugin.getLeaderboardGuiService().sortSlot()) {
            plugin.getLeaderboardGuiService().open(player, holder.type().next(), 0);
            return;
        }
        if (slot == config.getInt("gui.prev-slot", 48) && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getLeaderboardGuiService().open(player, holder.type(), holder.page() - 1);
            return;
        }
        if (slot == config.getInt("gui.next-slot", 50)) {
            int perPage = 10;
            int pages = Math.max(1, (plugin.getPlayerStatsService().top(holder.type(), 100).size() + perPage - 1) / perPage);
            if (holder.page() + 1 < pages) {
                SoundUtil.play(player, config, "page-turn");
                plugin.getLeaderboardGuiService().open(player, holder.type(), holder.page() + 1);
            }
        }
    }
}
