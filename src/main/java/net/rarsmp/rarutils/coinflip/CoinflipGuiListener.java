package net.rarsmp.rarutils.coinflip;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.Optional;
import java.util.UUID;

public final class CoinflipGuiListener implements Listener {

    private final RarUtils plugin;

    public CoinflipGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof CoinflipHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        event.setCancelled(true);
        if (holder.view() == CoinflipHolder.View.ANIMATION) {
            return;
        }

        SoundUtil.play(player, plugin.getCoinflipConfig(), "ui-click");
        FileConfiguration config = plugin.getCoinflipConfig();

        switch (holder.view()) {
            case LIST -> handleList(player, holder, event.getSlot());
            case CONFIRM -> handleConfirm(player, holder, event.getSlot());
            default -> {
            }
        }
    }

    private void handleList(Player player, CoinflipHolder holder, int slot) {
        FileConfiguration config = plugin.getCoinflipConfig();
        if (slot == config.getInt("settings.refresh-slot", 4)) {
            plugin.getCoinflipGuiService().markNavigating(player);
            plugin.getCoinflipGuiService().openList(player, holder.page());
            return;
        }
        CoinflipSort selectedSort = plugin.getCoinflipGuiService().sortForSlot(slot);
        if (selectedSort != null) {
            plugin.getCoinflipGuiService().setSort(player, selectedSort);
            plugin.getCoinflipGuiService().markNavigating(player);
            plugin.getCoinflipGuiService().openList(player, holder.page());
            return;
        }
        if (slot == config.getInt("settings.prev-slot", 48) && holder.page() > 0) {
            plugin.getCoinflipGuiService().markNavigating(player);
            plugin.getCoinflipGuiService().openList(player, holder.page() - 1);
            return;
        }
        if (slot == config.getInt("settings.next-slot", 50)) {
            int pages = Math.max(1, (plugin.getCoinflipService().sorted(holder.sort()).size()
                    + 27) / 28);
            if (holder.page() + 1 < pages) {
                plugin.getCoinflipGuiService().markNavigating(player);
                plugin.getCoinflipGuiService().openList(player, holder.page() + 1);
            }
            return;
        }

        UUID creatorId = plugin.getCoinflipGuiService().creatorForListSlot(player, holder.page(), slot);
        if (creatorId == null) {
            return;
        }
        if (creatorId.equals(player.getUniqueId())) {
            MessageUtil.sendFeature(player, config, "cannot-self");
            SoundUtil.play(player, config, "fail");
            return;
        }
        Optional<CoinflipEntry> entry = plugin.getCoinflipService().get(creatorId);
        entry.ifPresent(value -> {
            plugin.getCoinflipGuiService().markNavigating(player);
            plugin.getCoinflipGuiService().openConfirm(player, value);
        });
    }

    private void handleConfirm(Player player, CoinflipHolder holder, int slot) {
        FileConfiguration config = plugin.getCoinflipConfig();
        if (slot == config.getInt("gui.confirm.cancel-slot", 11)) {
            plugin.getCoinflipGuiService().markNavigating(player);
            plugin.getCoinflipGuiService().openList(player, 0);
            return;
        }
        if (slot != config.getInt("gui.confirm.confirm-slot", 15) || holder.targetCreator() == null) {
            return;
        }

        Optional<CoinflipEntry> entry = plugin.getCoinflipService().get(holder.targetCreator());
        if (entry.isEmpty()) {
            plugin.getCoinflipGuiService().markNavigating(player);
            plugin.getCoinflipGuiService().openList(player, 0);
            return;
        }

        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return;
        }
        CoinflipEntry flip = entry.get();
        if (!economy.hasBalance(player.getUniqueId(), flip.amount())) {
            MessageUtil.sendFeature(player, config, "not-enough-join",
                    "{amount}", economy.format(flip.amount()));
            SoundUtil.play(player, config, "fail");
            return;
        }

        player.closeInventory();
        plugin.getCoinflipService().beginMatch(player, flip);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof CoinflipHolder holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (holder.view() == CoinflipHolder.View.ANIMATION) {
            return;
        }
        if (plugin.getCoinflipGuiService().consumeNavigating(player)) {
            return;
        }
        if (holder.view() == CoinflipHolder.View.CONFIRM) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getCoinflipGuiService().openList(player, 0));
        }
    }
}
