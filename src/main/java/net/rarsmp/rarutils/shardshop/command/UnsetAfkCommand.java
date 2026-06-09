package net.rarsmp.rarutils.shardshop.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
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

public final class UnsetAfkCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public UnsetAfkCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getShardshopConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.afk.set")) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "no-permission-set");
            return true;
        }
        if (args.length == 0) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "usage-unsetafk");
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("all")) {
            int removed = plugin.getShardshopRepository().unsetAllAfk();
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-unset-all",
                    "{count}", String.valueOf(removed));
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("world")) {
            if (plugin.getShardshopRepository().unsetAfkWorld()) {
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-unset-world");
            }
            return true;
        }

        String name;
        if (args.length == 2 && (args[0].equalsIgnoreCase("spawn") || args[0].equalsIgnoreCase("location"))) {
            name = args[1].toLowerCase(Locale.ROOT);
        } else if (args.length == 1) {
            name = args[0].toLowerCase(Locale.ROOT);
        } else {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "usage-unsetafk");
            return true;
        }

        if (plugin.getShardshopRepository().unsetAfkPoint(name)) {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-unset-spawn",
                    "{name}", name);
        } else {
            MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "afk-not-found", "{spawn}", name);
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.afk.set")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            options.add("all");
            options.add("world");
            options.add("spawn");
            options.addAll(plugin.getAfkTeleportService().getPointIds());
            return filterStartsWith(args[0], options);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("spawn") || args[0].equalsIgnoreCase("location"))) {
            return filterStartsWith(args[1], plugin.getAfkTeleportService().getPointIds());
        }
        return Collections.emptyList();
    }

    private static List<String> filterStartsWith(String typed, List<String> options) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
