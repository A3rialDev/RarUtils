package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public final class GuardCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public GuardCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if (!player.hasPermission("rarutils.guard.admin")) {
            player.sendMessage(TextUtil.parse("&#FF5555You do not have permission."));
            return true;
        }
        if (args.length == 0) {
            sendUsage(player);
            return true;
        }
        GuardService guard = plugin.getGuardService();
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "wand" -> {
                player.getInventory().addItem(guard.createWand());
                player.sendMessage(TextUtil.parse("&#55FF55Region wand given."));
                yield true;
            }
            case "pos1" -> {
                guard.setPos1(player, player.getLocation());
                yield true;
            }
            case "pos2" -> {
                guard.setPos2(player, player.getLocation());
                yield true;
            }
            case "create" -> {
                if (args.length < 2) {
                    sendUsage(player);
                    yield true;
                }
                Boolean zoneNotify = null;
                int end = args.length;
                if (end > 2) {
                    Boolean parsed = GuardNotifyUtil.parseToggle(args[end - 1]);
                    if (parsed != null) {
                        zoneNotify = parsed;
                        end--;
                    }
                }
                String name;
                GuardZoneType type = GuardZoneType.GUARD;
                if (end >= 3) {
                    name = args[1];
                    type = GuardZoneType.parse(args[2]);
                } else if (end == 2 && GuardZoneType.isTypeKeyword(args[1])) {
                    name = args[1];
                    type = GuardZoneType.parse(args[1]);
                } else {
                    name = args[1];
                }
                yield guard.createRegion(player, name, type, zoneNotify);
            }
            case "createworld" -> {
                if (args.length < 2) {
                    sendUsage(player);
                    yield true;
                }
                Boolean zoneNotify = args.length >= 3 ? GuardNotifyUtil.parseToggle(args[2]) : null;
                yield guard.guardWorld(player, args[1], zoneNotify);
            }
            case "allowbreak" -> {
                if (args.length < 2) {
                    sendUsage(player);
                    yield true;
                }
                Player target = net.rarsmp.rarutils.util.PlayerMatchUtil.resolvePlayer(args[1]);
                if (target == null) {
                    MessageUtil.sendPlayerNotFound(player, "&#FF5555Player not found");
                    yield true;
                }
                guard.allowBreak(player, target);
                yield true;
            }
            default -> {
                sendUsage(player);
                yield true;
            }
        };
    }

    private void sendUsage(Player player) {
        player.sendMessage(TextUtil.parse("&#55AAFF/guard wand"));
        player.sendMessage(TextUtil.parse("&#55AAFF/guard pos1 &7| &fpos2 &7| &fcreate <name> [spawn|afk|rtp|custom] [notify-on|notify-off]"));
        player.sendMessage(TextUtil.parse("&#55AAFF/guard createworld <world> [notify-on|notify-off] &7| &fallowbreak <player>"));
        player.sendMessage(TextUtil.parse("&#55AAFF/rg settings <region> &7- &fopen region settings"));
        player.sendMessage(TextUtil.parse("&#55AAFF/rg <region> set <spawn|afk|rtp|custom> [notify-on|notify-off]"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0),
                    "wand", "pos1", "pos2", "create", "createworld", "allowbreak");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("create")) {
            return TabCompleteUtil.none();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("create")) {
            return TabCompleteUtil.guardZoneTypes(TabCompleteUtil.arg(args, 2));
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("create")) {
            return TabCompleteUtil.guardNotifyToggles(TabCompleteUtil.arg(args, 3));
        }
        if (args.length == 5 && args[0].equalsIgnoreCase("create")) {
            return TabCompleteUtil.guardNotifyToggles(TabCompleteUtil.arg(args, 4));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("createworld")) {
            return TabCompleteUtil.worldNames(TabCompleteUtil.arg(args, 1));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("createworld")) {
            return TabCompleteUtil.guardNotifyToggles(TabCompleteUtil.arg(args, 2));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("allowbreak")) {
            return TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 1), plugin);
        }
        return TabCompleteUtil.none();
    }
}
