package net.rarsmp.rarutils.market;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class MarketGuiListener implements Listener {

    private final RarUtils plugin;

    public MarketGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MarketHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        MarketGuiService gui = plugin.getMarketGuiService();
        MarketService service = plugin.getMarketService();
        if (gui == null || service == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        int slot = event.getSlot();
        FileConfiguration config = plugin.getMarketConfig();
        SoundUtil.play(player, config, "ui-click");

        if (slot == gui.resetClockSlot() || !gui.isTradeSlot(slot)) {
            return;
        }

        var trade = service.catalog().tradeAt(slot).orElse(null);
        if (trade == null) {
            return;
        }

        MarketService.PurchaseResult result = service.tryPurchase(player, trade);
        switch (result) {
            case PREMIUM_REQUIRED -> {
                SoundUtil.play(player, config, "fail");
                MessageUtil.sendFeature(player, config, "premium-required");
            }
            case LIMIT_REACHED -> {
                SoundUtil.play(player, config, "fail");
                MessageUtil.sendFeature(player, config, "purchase-limit",
                        "{limit}", String.valueOf(trade.maxPerDay()));
            }
            case INSUFFICIENT -> {
                SoundUtil.play(player, config, "fail");
                MessageUtil.sendFeature(player, config, "insufficient-items",
                        "{cost}", trade.costLabel());
            }
            case INVENTORY_FULL -> {
                SoundUtil.play(player, config, "fail");
                MessageUtil.sendFeature(player, config, "inventory-full");
            }
            case SUCCESS -> {
                SoundUtil.play(player, config, "purchase");
                MessageUtil.sendFeature(player, config, "purchased",
                        "{cost}", trade.costLabel(),
                        "{reward}", trade.rewardLabel());
                gui.open(player);
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof MarketHolder && event.getPlayer() instanceof Player player) {
            plugin.getMarketGuiService().stopTracking(player);
        }
    }
}
