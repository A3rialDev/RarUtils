package net.rarsmp.rarutils.economy;



import net.kyori.adventure.text.Component;

import net.kyori.adventure.title.Title;

import net.rarsmp.rarutils.RarUtils;

import net.rarsmp.rarutils.util.MessageUtil;

import net.rarsmp.rarutils.util.SoundUtil;

import net.rarsmp.rarutils.util.TextUtil;

import org.bukkit.Material;

import org.bukkit.configuration.file.FileConfiguration;

import org.bukkit.entity.Player;

import org.bukkit.event.EventHandler;

import org.bukkit.event.Listener;

import org.bukkit.event.inventory.InventoryCloseEvent;

import org.bukkit.inventory.ItemStack;



import java.time.Duration;



public final class SellGuiListener implements Listener {



    private final RarUtils plugin;



    public SellGuiListener(RarUtils plugin) {

        this.plugin = plugin;

    }



    public void reloadPrices() {

        plugin.getSellPriceService().reload();

    }



    @EventHandler

    public void onClose(InventoryCloseEvent event) {

        if (!(event.getInventory().getHolder() instanceof SellHolder)) {

            return;

        }

        if (!(event.getPlayer() instanceof Player player)) {

            return;

        }



        double total = 0.0;

        boolean soldAnything = false;

        for (ItemStack item : event.getInventory().getContents()) {

            if (item == null || item.getType() == Material.AIR) {

                continue;

            }

            double unitPrice = plugin.getSellPriceService().getPrice(item.getType());

            if (unitPrice <= 0.0) {

                player.getInventory().addItem(item);

                MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "sell-no-price",

                        "{item}", SellPriceService.formatMaterial(item.getType()));

                continue;

            }

            total += unitPrice * item.getAmount();

            soldAnything = true;

        }



        if (!soldAnything) {
            return;
        }



        plugin.getEconomyService().addBalance(player, total);

        plugin.getEconomyService().logSell(player, total, plugin.getEconomyService().getBalance(player));

        showSellFeedback(player, total);

    }



    private void showSellFeedback(Player player, double total) {

        FileConfiguration config = plugin.getEconomyConfig();

        String formatted = plugin.getEconomyService().format(total);

        String main = config.getString("sell.title.main", "&#2bfb33{balance}")

                .replace("{balance}", formatted)

                .replace("{amount}", plugin.getEconomyService().formatNumber(total));



        Title.Times times = Title.Times.times(

                Duration.ofMillis(config.getLong("sell.title.fade-in-ticks", 10) * 50L),

                Duration.ofMillis(config.getLong("sell.title.stay-ticks", 40) * 50L),

                Duration.ofMillis(config.getLong("sell.title.fade-out-ticks", 20) * 50L)

        );

        Component title = TextUtil.parse(main);

        player.showTitle(Title.title(title, Component.empty(), times));

        SoundUtil.play(player, config, "sell-success");

    }

}


