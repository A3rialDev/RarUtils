package net.rarsmp.rarutils.invsee.command;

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

public final class InvRollbackCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public InvRollbackCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getInvSeeConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.invrollback")) {
            MessageUtil.sendFeature(player, plugin.getInvSeeConfig(), "no-permission");
            return true;
        }
        if (args.length == 0) {
            MessageUtil.sendFeature(player, plugin.getInvSeeConfig(), "rollback-usage");
            return true;
        }

        String input = args[0];
        UUID targetUuid = plugin.getInventorySnapshotService().findTargetUuid(input);
        if (targetUuid == null) {
            if (plugin.getInventorySnapshotService().hasMultipleStoredMatches(input)
                    || PlayerMatchUtil.hasMultipleMatches(input)) {
                MessageUtil.sendFeature(player, plugin.getInvSeeConfig(), "multiple-players");
            } else {
                MessageUtil.sendFeature(player, plugin.getInvSeeConfig(), "player-not-found");
            }
            return true;
        }

        String targetName = plugin.getInventorySnapshotService().findTargetName(targetUuid, input);
        plugin.getInvRollbackGuiService().open(player, targetUuid, targetName, 0);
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
