package net.rarsmp.rarutils.warp.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class DelWarpCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public DelWarpCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getWarpsConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.warp.delete")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission-delete");
            return true;
        }
        if (args.length != 1) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "usage-delwarp");
            return true;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        if (plugin.getWarpService().getWarp(name).isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-not-found", "{warp}", name);
            return true;
        }
        plugin.getWarpService().deleteWarp(name).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-deleted", "{warp}", name)));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("rarutils.warp.delete")) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return plugin.getWarpService().getWarpNamesSorted().stream()
                    .filter(name -> name.startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
