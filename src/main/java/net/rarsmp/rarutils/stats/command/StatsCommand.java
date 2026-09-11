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

public final class StatsCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public StatsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getStatsConfig(), "player-only");
            return true;
        }

        if (args.length == 0) {
            plugin.getStatsGuiService().open(player, player.getUniqueId(), player.getName());
            return true;
        }

        if (!player.hasPermission("rarutils.profile.others")
                && !player.hasPermission("rarutils.stats.others")) {
            MessageUtil.sendFeature(player, plugin.getStatsConfig(), "no-permission");
            return true;
        }

        Player target = PlayerMatchUtil.resolvePlayer(args[0]);
        if (target != null) {
            plugin.getStatsGuiService().open(player, target.getUniqueId(), target.getName());
            return true;
        }
        if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
            MessageUtil.sendFeature(player, plugin.getStatsConfig(), "multiple-players");
            return true;
        }

        OfflinePlayer offline = plugin.getServer().getOfflinePlayer(args[0]);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            String name = offline.getName() != null ? offline.getName() : args[0];
            plugin.getStatsGuiService().open(player, offline.getUniqueId(), name);
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getStatsConfig(), "player-not-found");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                              @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && (sender.hasPermission("rarutils.profile.others")
                || sender.hasPermission("rarutils.stats.others"))) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return plugin.getServer().getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
