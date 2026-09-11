package net.rarsmp.rarutils.economy.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyAmountParser;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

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
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.pay", label)) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-usage");
            return true;
        }
        Double amount = EconomyAmountParser.parse(args[1]);
        if (amount == null || amount <= 0.0) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-invalid-amount");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            var bot = SpoofPlayerUtil.find(plugin, args[0]);
            if (bot != null) {
                if (bot.uuid().equals(player.getUniqueId())) {
                    MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-self");
                    return true;
                }
                String formatted = plugin.getEconomyService().format(amount);
                MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-sent",
                        "{amount}", formatted, "{player}", bot.name());
                return true;
            }
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-player-not-found");
            return true;
        }
        if (target.equals(player)) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "pay-self");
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
            return SpoofPlayerUtil.matchNames(plugin, args[0]);
        }
        if (args.length == 2) {
            return EconomyAmountParser.tabComplete(args[1]);
        }
        return Collections.emptyList();
    }
}
