package net.rarsmp.rarutils.stats.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.OfflinePlayer;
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
import java.util.UUID;

public final class PlaytimeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public PlaytimeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (plugin.getPlayerStatsService() == null) {
            return true;
        }

        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                MessageUtil.sendFeature(sender, plugin.getStatsConfig(), "player-only");
                return true;
            }
            sendPlaytime(sender, player.getUniqueId(), player.getName(), true);
            return true;
        }

        if (!sender.hasPermission("rarutils.playtime.others")) {
            MessageUtil.sendFeature(sender, plugin.getStatsConfig(), "no-permission");
            return true;
        }

        Player online = PlayerMatchUtil.resolvePlayer(args[0]);
        if (online != null) {
            sendPlaytime(sender, online.getUniqueId(), online.getName(), false);
            return true;
        }
        if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
            MessageUtil.sendFeature(sender, plugin.getStatsConfig(), "multiple-players");
            return true;
        }

        OfflinePlayer offline = plugin.getServer().getOfflinePlayer(args[0]);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            String name = offline.getName() != null ? offline.getName() : args[0];
            sendPlaytime(sender, offline.getUniqueId(), name, false);
            return true;
        }

        MessageUtil.sendFeature(sender, plugin.getStatsConfig(), "player-not-found");
        return true;
    }

    private void sendPlaytime(CommandSender sender, UUID uuid, String name, boolean self) {
        String formatted = plugin.getPlayerStatsService().formatPlaytime(
                plugin.getPlayerStatsService().playtimeSeconds(uuid));
        String key = self ? "playtime-self" : "playtime-other";
        if (self) {
            MessageUtil.sendFeature(sender, plugin.getStatsConfig(), key, "{playtime}", formatted);
        } else {
            MessageUtil.sendFeature(sender, plugin.getStatsConfig(), key,
                    "{player}", name, "{playtime}", formatted);
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("rarutils.playtime.others")) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return plugin.getServer().getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
