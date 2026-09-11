package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.service.GamemodeAccessService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class SpectatorCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SpectatorCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        GamemodeAccessService access = plugin.getGamemodeAccessService();
        if (access != null && args.length >= 1 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))) {
            return access.handleAdmin(sender, GameMode.SPECTATOR, args);
        }
        if (!sender.hasPermission("rarutils.spectator")) {
            sender.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        Player target = resolveTarget(sender, args);
        if (target == null) {
            return true;
        }

        if (access != null && !CreativeCommand.isStaffGrant(sender, target) && !access.canUseSpectator(target)) {
            access.deny(target, GameMode.SPECTATOR);
            return true;
        }
        CreativeCommand.applyGrant(plugin, sender, target, GameMode.SPECTATOR, "spectator-grant", StaffHistoryType.SPECTATOR, "/spectator", false);
        return true;
    }

    private Player resolveTarget(CommandSender sender, String[] args) {
        if (args.length >= 1) {
            Player target = PlayerMatchUtil.resolvePlayer(args[0]);
            if (target == null) {
                if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
                    sender.sendMessage(TextUtil.parse("&cMultiple players match that name."));
                } else {
                    MessageUtil.sendPlayerNotFound(sender, "&cPlayer not found");
                }
                return null;
            }
            return target;
        }
        if (sender instanceof Player player) {
            return player;
        }
        sender.sendMessage("Usage: /spectator [player]");
        return null;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            if (sender.isOp() || sender.hasPermission("rarutils.gamemode.admin")) {
                List<String> options = new java.util.ArrayList<>(PlayerMatchUtil.matchNames(args[0]));
                if ("add".startsWith(args[0].toLowerCase())) {
                    options.add(0, "add");
                }
                if ("remove".startsWith(args[0].toLowerCase())) {
                    options.add(0, "remove");
                }
                return options;
            }
            return PlayerMatchUtil.matchNames(args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))
                && (sender.isOp() || sender.hasPermission("rarutils.gamemode.admin"))) {
            return PlayerMatchUtil.matchNames(args[1]);
        }
        return Collections.emptyList();
    }
}
