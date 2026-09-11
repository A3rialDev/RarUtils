package net.rarsmp.rarutils.warp.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TabCompleteUtil;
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

public final class WarpsCommand implements CommandExecutor, TabCompleter {

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");

    private final RarUtils plugin;

    public WarpsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getWarpsConfig(), "player-only");
            return true;
        }

        if (args.length >= 1) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            return switch (sub) {
                case "gui", "menu" -> {
                    openGui(player);
                    yield true;
                }
                case "list" -> {
                    WarpCommand.listWarps(player, plugin);
                    yield true;
                }
                case "create", "set", "add" -> {
                    handleCreate(player, args);
                    yield true;
                }
                case "remove", "delete", "del" -> {
                    handleRemove(player, args);
                    yield true;
                }
                default -> {
                    MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "usage-warps");
                    yield true;
                }
            };
        }

        if (plugin.getWarpsConfig().getBoolean("gui.enabled", true)) {
            openGui(player);
        } else {
            WarpCommand.listWarps(player, plugin);
        }
        return true;
    }

    private void openGui(Player player) {
        if (plugin.getWarpService().getWarps().isEmpty()) {
            if (player.hasPermission("rarutils.warp.set")) {
                plugin.getWarpGuiService().open(player);
                return;
            }
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-warps");
            return;
        }
        plugin.getWarpGuiService().open(player);
    }

    private void handleCreate(Player player, String[] args) {
        if (!player.hasPermission("rarutils.warp.set")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission-set");
            return;
        }
        if (args.length < 2) {
            plugin.getSignSearchService().openWarpCreate(player);
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        if (!VALID_NAME.matcher(name).matches()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "invalid-name");
            return;
        }
        if (WarpShortcutListener.commandLabelTaken(name)) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "reserved-name", "{warp}", name);
            return;
        }
        Warp warp = Warp.fromLocation(name, plugin.getWarpService().serverName(), player.getLocation());
        plugin.getWarpService().createWarp(warp).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-created", "{warp}", name)));
    }

    private void handleRemove(Player player, String[] args) {
        if (!player.hasPermission("rarutils.warp.delete")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission-delete");
            return;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "usage-delwarp");
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        if (plugin.getWarpService().getWarp(name).isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-not-found", "{warp}", name);
            return;
        }
        plugin.getWarpService().deleteWarp(name).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-deleted", "{warp}", name)));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "gui", "list", "create", "remove");
        }
        if (args.length == 2 && ("remove".equalsIgnoreCase(args[0]) || "delete".equalsIgnoreCase(args[0])
                || "del".equalsIgnoreCase(args[0])) && sender.hasPermission("rarutils.warp.delete")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return plugin.getWarpService().getWarpNamesSorted().stream()
                    .filter(name -> name.startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
