package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class StatsGuiListener implements Listener {

    private final RarUtils plugin;

    public StatsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof StatsHolder)) {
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

        StatsGuiService statsGui = plugin.getStatsGuiService();
        if (statsGui == null || rawSlot != statsGui.leaderboardsSlot()) {
            return;
        }

        LeaderboardGuiService leaderboardGui = plugin.getLeaderboardGuiService();
        if (leaderboardGui == null) {
            return;
        }
        SoundUtil.play(player, plugin.getStatsConfig(), "ui-click");
        leaderboardGui.markNavigating(player);
        Bukkit.getScheduler().runTask(plugin, () -> leaderboardGui.openMain(player));
    }
}
