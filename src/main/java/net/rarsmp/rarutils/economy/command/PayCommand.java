package net.rarsmp.rarutils.economy.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class PayCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public PayCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.pay")) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-usage");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-player-not-found");
            return true;
        }
        if (target.equals(player)) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-self");
            return true;
        }
        double amount;
        try {
            amount = Double.parseDouble(args[1]);
        } catch (NumberFormatException ex) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-invalid-amount");
            return true;
        }
        if (amount <= 0.0) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-invalid-amount");
            return true;
        }
        if (!plugin.getEconomyService().removeBalance(player, amount)) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-insufficient");
            return true;
        }
        plugin.getEconomyService().addBalance(target, amount);
        plugin.getEconomyService().logPay(player, target, amount);
        String formatted = plugin.getEconomyService().format(amount);
        MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-sent",
                "{amount}", formatted, "{player}", target.getName());
        MessageUtil.sendFeature(target, plugin.getEconomyConfig(), "pay-received",
                "{amount}", formatted, "{player}", player.getName());
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    names.add(online.getName());
                }
            }
            return names;
        }
        return Collections.emptyList();
    }
}
