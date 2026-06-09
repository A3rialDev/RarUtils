package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.PluginMessages;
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
import java.util.Map;

public final class ChatHistoryCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public ChatHistoryCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }
        if (!player.hasPermission("rarutils.chathistory")) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }
        if (args.length == 0) {
            sendConfigMessage(player, "messages.usage-history", "{prefix} &fUsage: &7/chathistory &a<player>", Map.of());
            return true;
        }

        OfflinePlayer target = resolveTarget(args[0]);
        if (target == null) {
            if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
                sendConfigMessage(player, "messages.multiple-players", "{prefix} &cMultiple players match that name.", Map.of());
            } else {
                sendConfigMessage(player, "messages.player-not-found", "{prefix} &cPlayer not found.", Map.of());
            }
            return true;
        }

        String targetName = target.getName() == null ? args[0] : target.getName();
        plugin.getChatHistoryGuiService().open(
                player,
                target.getUniqueId(),
                targetName,
                0,
                ChatViolationSort.NEWEST,
                ChatViolationFilter.ALL,
                ""
        );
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
        OfflinePlayer offline = plugin.getServer().getOfflinePlayer(input);
        return offline.hasPlayedBefore() || offline.isOnline() ? offline : null;
    }

    private void sendConfigMessage(Player player, String path, String fallback, Map<String, String> placeholders) {
        FileConfiguration config = plugin.getChatFilterConfig();
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = config.getString(path, fallback);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            body = body.replace("{" + entry.getKey() + "}", entry.getValue());
        }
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
