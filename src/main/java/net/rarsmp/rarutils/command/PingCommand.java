package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class PingCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public PingCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.ping", label)) {
            player.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        FileConfiguration commands = plugin.getCommandsConfig();
        ConfigurationSection config = commands.getConfigurationSection("ping");
        if (config == null) {
            config = commands;
        }

        if (args.length == 0) {
            showPing(player, player.getPing(), true, null, config);
            return true;
        }

        if (!player.hasPermission("rarutils.ping.others")) {
            sendMessage(player, config, config.getString("messages.no-permission-others",
                    "{prefix} &cYou do not have permission to check other players' ping."));
            return true;
        }

        if (PlayerMatchUtil.hasMultipleMatches(args[0], plugin)) {
            sendMessage(player, config, config.getString("messages.multiple-players",
                    "{prefix} &cMultiple players match that name."));
            return true;
        }
        Player target = PlayerMatchUtil.resolvePlayer(args[0]);
        if (target != null) {
            showPing(player, target.getPing(), false, target.getName(), config);
            return true;
        }

        var bot = SpoofPlayerUtil.find(plugin, args[0]);
        if (bot != null) {
            showPing(player, bot.ping(), false, bot.name(), config);
            return true;
        }

        sendMessage(player, config, config.getString("messages.player-not-found",
                "{prefix} &cPlayer not found."));
        return true;
    }

    private void showPing(Player viewer, int ping, boolean isSelf, String targetName, ConfigurationSection config) {
        String coloredPing = pingColor(ping, config) + ping + "ms";

        if (isSelf) {
            String template = config.getString("messages.self",
                    "{prefix} &fYour ping: {ping}");
            sendMessage(viewer, config, template.replace("{ping}", coloredPing));
        } else {
            String template = config.getString("messages.other",
                    "{prefix} &a{player}'s &fping: {ping}");
            sendMessage(viewer, config, template
                    .replace("{player}", targetName)
                    .replace("{ping}", coloredPing));
        }
    }

    private String pingColor(int ping, ConfigurationSection config) {
        int good = config.getInt("thresholds.good", 80);
        int medium = config.getInt("thresholds.medium", 150);
        if (ping < good) {
            return config.getString("colors.good", "&#55ff55");
        }
        if (ping < medium) {
            return config.getString("colors.medium", "&#ffff55");
        }
        return config.getString("colors.bad", "&#ff5555");
    }

    private void sendMessage(Player player, ConfigurationSection config, String body) {
        String prefix = config.getString("prefix", "&#55ffff&lPING &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0], plugin);
        }
        return Collections.emptyList();
    }
}
