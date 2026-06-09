package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.AltService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class AltsCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public AltsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission("rarutils.alts")) {
            player.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        FileConfiguration config = plugin.getAltsConfig();
        String prefix = config.getString("prefix", "&#e67e22&lSTAFF &#888888▶");

        if (args.length == 0) {
            MessageUtil.sendPrefixed(player, prefix, config.getString("messages.usage", "{prefix} &fUsage: &7/alts &a<player>"));
            return true;
        }

        String input = args[0];
        UUID targetUuid = plugin.getAltService().findUuid(input);
        if (targetUuid == null) {
            if (plugin.getAltService().hasMultipleMatches(input)) {
                MessageUtil.sendPrefixed(player, prefix, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            } else {
                MessageUtil.sendPrefixed(player, prefix, config.getString("messages.player-not-found", "{prefix} &cPlayer not found."));
            }
            return true;
        }

        AltService.AltLookup lookup = plugin.getAltService().lookup(targetUuid);

        if (lookup.ips().isEmpty()) {
            MessageUtil.sendPrefixed(player, prefix, config.getString("messages.no-alts", "{prefix} &fNo linked accounts found for &a{player}")
                    .replace("{player}", lookup.primaryName()));
            return true;
        }

        MessageUtil.sendPrefixed(player, prefix, config.getString("messages.header", "{prefix} &fLinked accounts for &a{player}")
                .replace("{player}", lookup.primaryName()));

        Set<String> allAccounts = new LinkedHashSet<>();
        for (AltService.AltAccount account : lookup.linkedAccounts()) {
            allAccounts.add(account.latestName());
            allAccounts.addAll(account.knownNames());
        }

        for (String ip : lookup.ips()) {
            player.sendMessage(TextUtil.parse("&8IP Address"));
            player.sendMessage(TextUtil.parse("&7"));
            player.sendMessage(TextUtil.parse("&#e67e22Information"));
            player.sendMessage(TextUtil.parse("&f" + ip));
            player.sendMessage(TextUtil.parse("&fAssociated accounts:"));

            List<String> accounts = lookup.accountsByIp().getOrDefault(ip, List.of());
            if (accounts.isEmpty()) {
                player.sendMessage(TextUtil.parse("&7▶ &a" + lookup.primaryName()));
            } else {
                for (String account : accounts) {
                    player.sendMessage(TextUtil.parse("&7▶ &a" + account));
                }
            }
            player.sendMessage(TextUtil.parse("&7"));
        }

        if (allAccounts.size() > 1) {
            MessageUtil.sendPrefixed(player, prefix, "&fTotal linked accounts: &a" + allAccounts.size());
        }

        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return plugin.getAltService().matchKnownNames(args[0]);
        }
        return Collections.emptyList();
    }
}
