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

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.ArrayList;

public final class DelHomeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public DelHomeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getHomesConfig(), "player-only");
            return true;
        }

        if (args.length == 1) {
            return deleteOwnHome(player, args[0]);
        }
        if (args.length == 2) {
            return deleteOtherHome(player, args[0], args[1]);
        }

        MessageUtil.sendFeature(player, plugin.getHomesConfig(), "delhome-usage");
        return true;
    }

    private boolean deleteOwnHome(Player player, String name) {
        if (!player.hasPermission("rarutils.home.delete")) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission");
            return true;
        }
        if (plugin.getHomeService().getHome(player.getUniqueId(), name).isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-not-found");
            return true;
        }
        plugin.getHomeService().deleteHome(player.getUniqueId(), name).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-deleted", "{name}", name)));
        return true;
    }

    private boolean deleteOtherHome(Player player, String targetInput, String homeName) {
        if (!canDeleteOthers(player)) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission");
            return true;
        }

        OfflinePlayer target = resolveTarget(targetInput);
        if (target == null) {
            if (PlayerMatchUtil.hasMultipleMatches(targetInput)) {
                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-multiple-players");
            } else {
                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-player-not-found");
            }
            return true;
        }

        UUID targetUuid = target.getUniqueId();
        String targetName = target.getName() != null ? target.getName() : targetInput;

        plugin.getHomeService().fetchHomes(targetUuid).thenAccept(homes -> {
            plugin.getHomeService().populateCache(targetUuid, homes);
            boolean exists = homes.stream().anyMatch(h -> h.getName().equalsIgnoreCase(homeName));
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (!exists) {
                    MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-not-found");
                    return;
                }
                plugin.getHomeService().deleteHome(targetUuid, homeName).thenRun(() ->
                        plugin.getServer().getScheduler().runTask(plugin, () ->
                                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-deleted",
                                        "{name}", homeName, "{player}", targetName)));
            });
        });
        return true;
    }

    private boolean canDeleteOthers(Player player) {
        return player.isOp() || player.hasPermission("rarutils.hadmin");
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
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            plugin.getHomeService().getHomeNames(player.getUniqueId()).stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .forEach(matches::add);
            if (canDeleteOthers(player)) {
                plugin.getServer().getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                        .filter(name -> matches.stream().noneMatch(existing -> existing.equalsIgnoreCase(name)))
                        .forEach(matches::add);
            }
            return matches;
        }

        if (args.length == 2 && canDeleteOthers(player)) {
            OfflinePlayer target = resolveTarget(args[0]);
            if (target == null) {
                return Collections.emptyList();
            }
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return plugin.getHomeService().getHomeNames(target.getUniqueId()).stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }

        return Collections.emptyList();
    }
}
