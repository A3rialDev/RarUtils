package net.rarsmp.rarutils.warp.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.warp.Warp;
import net.rarsmp.rarutils.warp.WarpShortcutListener;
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
import java.util.regex.Pattern;

public final class SetWarpCommand implements CommandExecutor, TabCompleter {

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");

    private final RarUtils plugin;

    public SetWarpCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getWarpsConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.warp.set")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission-set");
            return true;
        }
        if (args.length != 1) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "usage-setwarp");
            return true;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        if (!VALID_NAME.matcher(name).matches()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "invalid-name");
            return true;
        }
        if (WarpShortcutListener.commandLabelTaken(name)) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "reserved-name", "{warp}", name);
            return true;
        }

        Warp warp = Warp.fromLocation(name, plugin.getWarpService().serverName(), player.getLocation());
        plugin.getWarpService().createWarp(warp).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-created", "{warp}", name)));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        return Collections.emptyList();
    }
}
