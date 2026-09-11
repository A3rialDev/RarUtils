package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.OfflinePlayer;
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

public final class MonitorCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public MonitorCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if (!player.hasPermission("rarutils.monitor")) {
            sendMessage(player, "messages.no-permission", "{prefix} &#FF0000You do not have permission.");
            return true;
        }
        if (args.length == 0) {
            sendMessage(player, "messages.usage", "{prefix} &fUsage: &7/monitor &a<player>");
            return true;
        }

        OfflinePlayer target = resolveTarget(args[0]);
        if (target == null) {
            if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
                sendMessage(player, "messages.multiple-players", "{prefix} &#FF0000Multiple players match that name.");
            } else {
                sendMessage(player, "messages.player-not-found", "{prefix} &#FF0000Player not found.");
            }
            return true;
        }

        String targetName = target.getName() != null ? target.getName() : args[0];
        plugin.getMonitorGuiService().open(player, target.getUniqueId(), targetName);
        return true;
    }

    private OfflinePlayer resolveTarget(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online;
        }
        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            return null;
        }
        UUID stored = plugin.getStaffHistoryService().findTargetUuid(input);
        if (stored != null) {
            return plugin.getServer().getOfflinePlayer(stored);
        }
        OfflinePlayer offline = plugin.getServer().getOfflinePlayer(input);
        return offline.hasPlayedBefore() || offline.isOnline() ? offline : null;
    }

    private void sendMessage(Player player, String path, String fallback) {
        FileConfiguration config = plugin.getMonitorConfig();
        String prefix = config.getString("prefix", "&#cc2ffa&lMONITOR &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, config.getString(path, fallback));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
