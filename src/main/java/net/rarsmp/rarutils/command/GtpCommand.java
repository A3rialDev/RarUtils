package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.LastLocationService;
import net.rarsmp.rarutils.service.LastLocationService.LocationRecord;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GtpCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final LastLocationService lastLocationService;

    public GtpCommand(RarUtils plugin) {
        this.plugin = plugin;
        this.lastLocationService = plugin.getLastLocationService();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission("rarutils.gtp")) {
            player.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        FileConfiguration commands = plugin.getCommandsConfig();
        ConfigurationSection config = commands.getConfigurationSection("gtp");
        if (config == null) {
            config = commands;
        }

        if (args.length != 1) {
            sendMessage(player, config, config.getString("messages.usage", "{prefix} &fUsage: &7/gtp &a<player>"));
            return true;
        }

        String input = args[0];

        if (input.equalsIgnoreCase(player.getName())) {
            sendMessage(player, config, config.getString("messages.self-teleport", "{prefix} &cYou cannot teleport to yourself."));
            return true;
        }

        // Try online first
        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            sendMessage(player, config, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            return true;
        }
        Player onlineTarget = PlayerMatchUtil.resolvePlayer(input);
        if (onlineTarget != null) {
            player.teleport(onlineTarget);
            SoundUtil.play(player, config, "command");
            sendMessage(player, config, config.getString("messages.success", "{prefix} &fYou teleported to &a{player}")
                    .replace("{player}", onlineTarget.getName()));
            String notify = config.getString("messages.notify-target", "");
            if (!notify.isBlank()) {
                sendMessage(onlineTarget, config, notify.replace("{sender}", player.getName()));
            }
            logAction(player, "/gtp", "Teleported to " + onlineTarget.getName());
            return true;
        }

        // Try offline
        if (lastLocationService.hasMultipleOfflineMatches(input)) {
            sendMessage(player, config, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            return true;
        }
        LocationRecord record = lastLocationService.getLastLocation(input);
        if (record != null) {
            Location loc = record.toLocation();
            if (loc == null) {
                sendMessage(player, config, config.getString("messages.world-not-loaded", "{prefix} &cTheir world is not loaded."));
                return true;
            }
            player.teleport(loc);
            SoundUtil.play(player, config, "command");
            sendMessage(player, config, config.getString("messages.success-offline",
                            "{prefix} &fYou teleported to &a{player}'s &flast location")
                    .replace("{player}", record.name()));
            logAction(player, "/gtp", "Teleported to " + record.name() + "'s last location");
            return true;
        }

        sendMessage(player, config, config.getString("messages.player-not-found", "{prefix} &cPlayer not found."));
        return true;
    }

    private void logAction(Player player, String command, String detail) {
        if (plugin.getFeatureManager().isEnabled("staffhistory")) {
            plugin.getStaffHistoryService().logEvent(player, command, detail, true);
        }
    }

    private void sendMessage(Player player, ConfigurationSection config, String body) {
        String prefix = config.getString("prefix", "&#55ffaa&lGTP &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length != 1) {
            return Collections.emptyList();
        }
        List<String> completions = new ArrayList<>(PlayerMatchUtil.matchNames(args[0]));
        for (String name : lastLocationService.matchNames(args[0])) {
            if (!completions.contains(name)) {
                completions.add(name);
            }
        }
        return completions;
    }
}
