package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.GameMode;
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

public final class CreativeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public CreativeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.creative")) {
            sender.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        Player target = resolveTarget(sender, args);
        if (target == null) {
            return true;
        }

        applyGrant(sender, target, GameMode.CREATIVE, "creative-grant", StaffHistoryType.CREATIVE, "/creative", true);
        return true;
    }

    static void applyGrant(
            RarUtils plugin,
            CommandSender sender,
            Player target,
            GameMode mode,
            String grantSectionKey,
            StaffHistoryType historyType,
            String commandLabel,
            boolean logAsActive
    ) {
        plugin.getGamemodeGrantService().apply(target, mode);
        ConfigurationSection gamemode = gamemodeSection(plugin);
        SoundUtil.play(target, gamemode, "command");

        ConfigurationSection grant = gamemode.getConfigurationSection(grantSectionKey);
        String prefix = grant != null
                ? grant.getString("prefix", "&#55f629&lGAMEMODE &#888888▶")
                : gamemode.getString("prefix", "&#55f629&lGAMEMODE &#888888▶");

        if (sender.equals(target)) {
            String body = grant != null
                    ? grant.getString("granted-self", "{prefix} &fGamemode updated.")
                    : "{prefix} &fGamemode updated.";
            MessageUtil.sendPrefixed(target, prefix, body);
        } else {
            String grantedOther = grant != null
                    ? grant.getString("granted-other", "{prefix} &fSet &a{player}")
                    : "{prefix} &fSet &a{player}";
            String received = grant != null
                    ? grant.getString("received", "{prefix} &fUpdated by &a{sender}")
                    : "{prefix} &fUpdated by &a{sender}";
            MessageUtil.sendPrefixed(sender, prefix, grantedOther.replace("{player}", target.getName()));
            MessageUtil.sendPrefixed(target, prefix, received.replace("{sender}", sender.getName()));
        }

        if (plugin.getFeatureManager().isEnabled("staffhistory") && sender instanceof Player staff) {
            plugin.getStaffHistoryService().logStaffAction(
                    staff,
                    target,
                    commandLabel,
                    "Set to " + mode.name().toLowerCase() + " mode",
                    historyType,
                    logAsActive
            );
        }
    }

    private void applyGrant(CommandSender sender, Player target, GameMode mode, String grantKey, StaffHistoryType type, String label, boolean active) {
        applyGrant(plugin, sender, target, mode, grantKey, type, label, active);
    }

    private Player resolveTarget(CommandSender sender, String[] args) {
        if (args.length >= 1) {
            Player target = PlayerMatchUtil.resolvePlayer(args[0]);
            if (target == null) {
                if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
                    sender.sendMessage(TextUtil.parse("&cMultiple players match that name."));
                } else {
                    sender.sendMessage(TextUtil.parse("&cPlayer not found."));
                }
                return null;
            }
            return target;
        }
        if (sender instanceof Player player) {
            return player;
        }
        sender.sendMessage("Usage: /creative [player]");
        return null;
    }

    private static ConfigurationSection gamemodeSection(RarUtils plugin) {
        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection section = config.getConfigurationSection("gamemode");
        return section != null ? section : config;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
