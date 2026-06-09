package net.rarsmp.rarutils.economy.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class MoneyHistoryCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public MoneyHistoryCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getEconomyHistoryConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.moneyhistory")) {
            MessageUtil.sendFeature(player, plugin.getEconomyHistoryConfig(), "no-permission");
            return true;
        }
        if (args.length == 0) {
            MessageUtil.sendFeature(player, plugin.getEconomyHistoryConfig(), "usage");
            return true;
        }

        UUID targetUuid = plugin.getEconomyHistoryService().findTargetUuid(args[0]);
        if (targetUuid == null) {
            MessageUtil.sendFeature(player, plugin.getEconomyHistoryConfig(), "player-not-found");
            return true;
        }
        String targetName = plugin.getEconomyHistoryService().findTargetName(targetUuid, args[0]);
        plugin.getEconomyHistoryGuiService().open(player, targetUuid, targetName, 0);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
