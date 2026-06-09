package net.rarsmp.rarutils.home.command;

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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class HadminCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public HadminCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getHomesConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.hadmin") && !player.isOp()) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission");
            return true;
        }
        if (args.length < 1) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-usage");
            return true;
        }

        OfflinePlayer target = resolveTarget(args[0]);
        if (target == null) {
            if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-multiple-players");
            } else {
                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-player-not-found");
            }
            return true;
        }

        String targetName = target.getName() != null ? target.getName() : args[0];

        plugin.getHomeService().fetchHomes(target.getUniqueId()).thenAccept(homes ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    plugin.getHomeService().populateCache(target.getUniqueId(), homes);
                    plugin.getHomeGuiService().openAdminMain(player, target.getUniqueId(), targetName);
                }));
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
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline;
        }
        return null;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1 || (!sender.hasPermission("rarutils.hadmin") && !sender.isOp())) {
            return Collections.emptyList();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(online.getName());
            }
        }
        return matches;
    }
}
