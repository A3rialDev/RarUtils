package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.FlyService;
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

public final class FlyCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public FlyCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        FlyService fly = plugin.getFlyService();
        if (fly == null) {
            return true;
        }
        if (args.length >= 1 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))) {
            return fly.handleAdmin(sender, args);
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use /fly.");
            return true;
        }
        fly.toggle(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            if (sender.isOp() || sender.hasPermission("rarutils.fly.admin")) {
                if ("add".startsWith(args[0].toLowerCase())) {
                    options.add("add");
                }
                if ("remove".startsWith(args[0].toLowerCase())) {
                    options.add("remove");
                }
            }
            return options;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))
                && (sender.isOp() || sender.hasPermission("rarutils.fly.admin"))) {
            return net.rarsmp.rarutils.util.PlayerMatchUtil.matchNames(args[1]);
        }
        return Collections.emptyList();
    }
}
