package net.rarsmp.rarutils.stats.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.stats.LeaderboardType;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class LeaderboardsCommand implements CommandExecutor, TabCompleter {

    private static final List<String> FEATURES = Arrays.stream(LeaderboardType.values())
            .map(LeaderboardType::key)
            .toList();

    private final RarUtils plugin;

    public LeaderboardsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getLeaderboardsConfig(), "player-only");
            return true;
        }
        plugin.getLeaderboardGuiService().openMain(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return FEATURES.stream()
                    .filter(f -> f.startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
