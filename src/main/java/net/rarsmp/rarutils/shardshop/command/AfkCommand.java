package net.rarsmp.rarutils.shardshop.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.AfkPoint;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

public final class AfkCommand implements CommandExecutor, TabCompleter {

    private static final String AFK_GUI_KEY = "afk-gui";

    private final RarUtils plugin;

    public AfkCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        FileConfiguration config = plugin.getShardshopConfig();

        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, config, "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.afk", label)) {
            MessageUtil.sendFeature(player, config, "no-permission");
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("gui")) {
            if (args.length == 1) {
                boolean enabled = isAfkGuiEnabled(player, config);
                MessageUtil.sendFeature(player, config, enabled ? "gui-status-on" : "gui-status-off");
                return true;
            }
            return handleGuiToggle(player, args[1], config);
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("remove")) {
            if (!player.hasPermission("rarutils.afk.set")) {
                MessageUtil.sendFeature(player, config, "no-permission-set");
                return true;
            }
            if (args.length < 2) {
                MessageUtil.sendFeature(player, config, "usage-afk-remove");
                return true;
            }
            String removeName = args[1].toLowerCase(Locale.ROOT);
            if (plugin.getShardshopRepository().unsetAfkPoint(removeName)) {
                MessageUtil.sendFeature(player, config, "afk-unset-spawn", "{name}", removeName);
            } else {
                MessageUtil.sendFeature(player, config, "afk-not-found", "{spawn}", removeName);
            }
            return true;
        }

        if (args.length == 0) {
            if (plugin.getAfkTeleportService().isInAfkZone(player)) {
                plugin.getAfkTeleportService().leaveAfk(player);
                return true;
            }
            if (isAfkGuiEnabled(player, config)) {
                plugin.getAfkGuiService().open(player);
            } else {
                plugin.getAfkTeleportService().teleport(player);
            }
            return true;
        }

        String pointId = args[0].toLowerCase(Locale.ROOT);
        if (!plugin.getAfkTeleportService().isValidPoint(pointId)) {
            MessageUtil.sendFeature(player, config, "afk-not-found", "{spawn}", pointId);
            return true;
        }

        plugin.getAfkTeleportService().teleportToPoint(player, pointId);
        return true;
    }

    private boolean handleGuiToggle(Player player, String toggle, FileConfiguration config) {
        Boolean enabled = parseToggle(toggle);
        if (enabled == null) {
            MessageUtil.sendUsage(player, config, "gui-usage");
            return true;
        }
        plugin.getPlayerSettingsService().setEnabled(player, AFK_GUI_KEY, enabled);
        MessageUtil.sendFeature(player, config, enabled ? "gui-enabled" : "gui-disabled");
        return true;
    }

    private boolean isAfkGuiEnabled(Player player, FileConfiguration config) {
        return plugin.getPlayerSettingsService().getBooleanOrDefault(
                player,
                AFK_GUI_KEY,
                config.getBoolean("teleport.open-gui-on-command", false));
    }

    private @Nullable Boolean parseToggle(String input) {
        return switch (input.toLowerCase(Locale.ROOT)) {
            case "on", "true", "enable", "enabled" -> true;
            case "off", "false", "disable", "disabled" -> false;
            default -> null;
        };
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.afk")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            options.add("gui");
            if (sender.hasPermission("rarutils.afk.set")) {
                options.add("remove");
            }
            FileConfiguration config = plugin.getShardshopConfig();
            for (String id : plugin.getAfkTeleportService().getPointIds()) {
                AfkPoint point = AfkPoint.fromConfig(config, id);
                if (point != null && point.enabled()) {
                    options.add(id);
                }
            }
            IntStream.rangeClosed(1, 9)
                    .mapToObj(String::valueOf)
                    .filter(id -> !options.contains(id) && plugin.getAfkTeleportService().isValidPoint(id))
                    .forEach(options::add);
            return filterStartsWith(args[0], options);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remove") && sender.hasPermission("rarutils.afk.set")) {
            return filterStartsWith(args[1], plugin.getAfkTeleportService().getPointIds());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gui")) {
            return filterStartsWith(args[1], List.of("on", "off"));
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
