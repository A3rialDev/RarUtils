package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class DuelSpectateGuiListener implements Listener {

    private final RarUtils plugin;

    public DuelSpectateGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DuelSpectateHolder holder)) {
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

        FileConfiguration config = plugin.getDuelConfig();
        DuelSpectateGuiService gui = plugin.getDuelSpectateGuiService();
        DuelSpectatorService spectatorService = plugin.getDuelSpectatorService();
        if (gui == null || spectatorService == null) {
            return;
        }

        int slot = event.getSlot();
        SoundUtil.play(player, config, "ui-click");

        if (slot == config.getInt("gui.spectate.prev-slot", 45) && holder.page() > 0) {
            gui.markNavigating(player);
            gui.open(player, holder.page() - 1, holder.search());
            return;
        }
        if (slot == config.getInt("gui.spectate.next-slot", 49)) {
            int pages = Math.max(1, (spectatorService.listMatches(holder.search(), holder.sort()).size() + 44) / 45);
            if (holder.page() + 1 < pages) {
                gui.markNavigating(player);
                gui.open(player, holder.page() + 1, holder.search());
            }
            return;
        }
        if (slot == config.getInt("gui.spectate.search-slot", 46)) {
            if (plugin.getDuelSpectateSignService() != null) {
                plugin.getDuelSpectateSignService().openSearch(player, holder.page(), holder.sort(), holder.search());
            }
            return;
        }
        if (slot == config.getInt("gui.spectate.refresh-slot", 47)) {
            gui.markNavigating(player);
            gui.open(player, holder.page(), holder.search());
            return;
        }
        if (slot == config.getInt("gui.spectate.sort-slot", 48)) {
            gui.cycleSort(player);
            gui.markNavigating(player);
            gui.open(player, holder.page(), holder.search());
            return;
        }

        DuelSpectatorService.SpectateMatch match = gui.matchAt(player, holder.page(), holder.search(), slot);
        if (match != null) {
            Player target = player.getServer().getPlayer(match.winnerId());
            if (target != null && target.isOnline()) {
                player.closeInventory();
                spectatorService.spectateTarget(player, target);
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof DuelSpectateHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (plugin.getDuelSpectateGuiService() != null && plugin.getDuelSpectateGuiService().consumeNavigating(player)) {
            return;
        }
    }
}
