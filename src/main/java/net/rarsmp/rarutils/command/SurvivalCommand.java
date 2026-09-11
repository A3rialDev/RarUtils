package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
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

public final class SurvivalCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public SurvivalCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.survival")) {
            sender.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        Player target = resolveTarget(sender, args);
        if (target == null) {
            return true;
        }

        CreativeCommand.applyGrant(plugin, sender, target, GameMode.SURVIVAL, "survival-grant", StaffHistoryType.GAMEMODE, "/survival", true);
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
        sender.sendMessage("Usage: /survival [player]");
        return null;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
