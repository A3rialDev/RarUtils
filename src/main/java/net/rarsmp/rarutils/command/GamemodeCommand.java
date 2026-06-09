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

public final class GamemodeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final GameMode targetMode;

    public GamemodeCommand(RarUtils plugin, GameMode targetMode) {
        this.plugin = plugin;
        this.targetMode = targetMode;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length >= 1) {
            return handleOther(sender, args[0], label);
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission("rarutils.gamemode")) {
            player.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        GameMode newMode = resolveMode(player.getGameMode());
        apply(player, sender, newMode, label);
        return true;
    }

    private boolean handleOther(CommandSender sender, String playerName, String label) {
        if (!sender.hasPermission("rarutils.gamemode.others")) {
            sender.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        Player target = PlayerMatchUtil.resolvePlayer(playerName);
        if (target == null) {
            if (PlayerMatchUtil.hasMultipleMatches(playerName)) {
                sender.sendMessage(TextUtil.parse("&cMultiple players match that name."));
            } else {
                sender.sendMessage(TextUtil.parse("&cPlayer not found."));
            }
            return true;
        }

        apply(target, sender, targetMode, label);
        return true;
    }

    private void apply(Player target, CommandSender sender, GameMode mode, String label) {
        plugin.getGamemodeGrantService().apply(target, mode);
        ConfigurationSection config = gamemodeSection();
        SoundUtil.play(target, config, "command");

        if (sender instanceof Player staff && !staff.equals(target)) {
            sendGrantMessages(config, mode, sender, target);
        } else {
            sendGamemodeMessage(target, mode, config);
        }

        if (plugin.getFeatureManager().isEnabled("staffhistory") && sender instanceof Player staff) {
            plugin.getStaffHistoryService().logStaffAction(
                    staff,
                    target,
                    "/" + label,
                    "Changed gamemode to " + mode.name().toLowerCase(),
                    staffHistoryType(mode),
                    mode != GameMode.SPECTATOR
            );
        }
    }

    private GameMode resolveMode(GameMode current) {
        if (current == targetMode) {
            return GameMode.SURVIVAL;
        }
        return targetMode;
    }

    private void sendGamemodeMessage(Player player, GameMode mode, ConfigurationSection config) {
        String prefix = config.getString("prefix", "&#55f629&lGAMEMODE &#888888▶");
        String messageKey = switch (mode) {
            case CREATIVE -> "messages.creative";
            case SPECTATOR -> "messages.spectator";
            default -> "messages.survival";
        };
        MessageUtil.sendPrefixed(player, prefix, config.getString(messageKey, "{prefix} &fGamemode updated."));
    }

    private void sendGrantMessages(ConfigurationSection config, GameMode mode, CommandSender sender, Player target) {
        String sectionKey = switch (mode) {
            case CREATIVE -> "creative-grant";
            case SPECTATOR -> "spectator-grant";
            default -> "survival-grant";
        };
        ConfigurationSection grant = config.getConfigurationSection(sectionKey);
        if (grant == null) {
            sendGamemodeMessage(target, mode, config);
            return;
        }

        String prefix = grant.getString("prefix", config.getString("prefix", "&#55f629&lGAMEMODE &#888888▶"));
        MessageUtil.sendPrefixed(sender, prefix, grant.getString("granted-other", "{prefix} &fUpdated &a{player}")
                .replace("{player}", target.getName()));
        MessageUtil.sendPrefixed(target, prefix, grant.getString("received", "{prefix} &fUpdated by &a{sender}")
                .replace("{sender}", sender.getName()));
    }

    private StaffHistoryType staffHistoryType(GameMode mode) {
        return switch (mode) {
            case CREATIVE -> StaffHistoryType.CREATIVE;
            case SPECTATOR -> StaffHistoryType.SPECTATOR;
            default -> StaffHistoryType.GAMEMODE;
        };
    }

    private ConfigurationSection gamemodeSection() {
        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection section = config.getConfigurationSection("gamemode");
        return section != null ? section : config;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("rarutils.gamemode.others")) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
