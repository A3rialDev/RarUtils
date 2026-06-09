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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class WarpCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public WarpCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getWarpsConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.warp")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission");
            return true;
        }
        if (args.length == 0) {
            listWarps(player, plugin);
            return true;
        }

        String warpName = args[0].toLowerCase(Locale.ROOT);
        plugin.getWarpService().getWarp(warpName).ifPresentOrElse(
                warp -> plugin.getWarpTeleportService().beginTeleport(player, warp),
                () -> MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-not-found", "{warp}", warpName));
        return true;
    }

    public static void listWarps(Player player, RarUtils plugin) {
        var warps = plugin.getWarpService().getWarpNamesSorted();
        if (warps.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-warps");
        } else {
            String destinations = warps.stream()
                    .map(name -> "&#ffb347" + name)
                    .reduce((a, b) -> a + "&#AAAAAA, " + b)
                    .orElse("");
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-list", "{destinations}", destinations);
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.warp")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> completions = new ArrayList<>(plugin.getWarpService().getWarpNamesSorted().stream()
                    .filter(name -> name.startsWith(prefix))
                    .toList());
            return completions;
        }
        return Collections.emptyList();
    }
}
