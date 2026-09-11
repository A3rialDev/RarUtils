package net.rarsmp.rarutils.command;



import net.rarsmp.rarutils.RarUtils;

import net.rarsmp.rarutils.service.StorePurchaseAnnouncementService;

import net.rarsmp.rarutils.util.TabCompleteUtil;

import org.bukkit.command.Command;

import org.bukkit.command.CommandExecutor;

import org.bukkit.command.CommandSender;

import org.bukkit.command.TabCompleter;

import org.jetbrains.annotations.NotNull;

import org.jetbrains.annotations.Nullable;



import java.util.List;



public final class StorePurchaseCommand implements CommandExecutor, TabCompleter {



    private final RarUtils plugin;



    public StorePurchaseCommand(RarUtils plugin) {

        this.plugin = plugin;

    }



    @Override

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,

                             @NotNull String label, @NotNull String[] args) {

        if (!sender.hasPermission("rarutils.store.announce") && !(sender instanceof org.bukkit.command.ConsoleCommandSender)) {

            sender.sendMessage("No permission.");

            return true;

        }



        StorePurchaseAnnouncementService service = plugin.getStorePurchaseAnnouncementService();

        if (service == null) {

            return true;

        }



        if (args.length < 2) {

            sender.sendMessage("Usage: /storepurchase <player> <amount> [package]");

            return true;

        }



        double amount;

        try {

            amount = Double.parseDouble(args[1].replace("$", "").replace(",", ""));

        } catch (NumberFormatException ex) {

            sender.sendMessage("Amount must be a number.");

            return true;

        }



        String packageName = args.length >= 3

                ? String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length))

                : "Store Purchase";



        service.handlePurchase(args[0], amount, packageName);

        return true;

    }



    @Override

    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,

                                                @NotNull String alias, @NotNull String[] args) {

        if (args.length == 1) {

            return TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 0));

        }

        return TabCompleteUtil.none();

    }

}


