package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class StaffHistoryCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public StaffHistoryCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission("rarutils.staffhistory")) {
            sendMessage(player, plugin.getStaffHistoryConfig().getString("messages.no-permission", "{prefix} &cYou do not have permission."));
            return true;
        }

        FileConfiguration config = plugin.getStaffHistoryConfig();
        if (args.length == 0) {
            sendMessage(player, config.getString("messages.usage", "{prefix} &fUsage: &7/staffhistory &a<player>"));
            return true;
        }

        String input = args[0];
        UUID targetUuid = plugin.getStaffHistoryService().findTargetUuid(input);
        if (targetUuid == null) {
            if (plugin.getStaffHistoryService().hasMultipleStoredMatches(input) || PlayerMatchUtil.hasMultipleMatches(input)) {
                sendMessage(player, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            } else {
                sendMessage(player, config.getString("messages.player-not-found", "{prefix} &cPlayer not found."));
            }
            return true;
        }

        Player online = PlayerMatchUtil.resolvePlayer(input);
        String targetName = online != null
                ? online.getName()
                : plugin.getStaffHistoryService().findTargetName(targetUuid, input);

        plugin.getStaffHistoryGuiService().open(player, targetUuid, targetName, 0, StaffHistorySort.NEWEST, StaffHistoryFilter.ALL, "");
        return true;
    }

    private void sendMessage(Player player, String body) {
        String prefix = plugin.getStaffHistoryConfig().getString("prefix", "&#5b8def&lSTAFF HISTORY &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
