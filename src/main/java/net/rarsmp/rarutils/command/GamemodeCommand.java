package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.MessageDelivery;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class GamemodeCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final GameMode targetMode;

    public GamemodeCommand(RarUtils plugin, GameMode targetMode) {
        this.plugin = plugin;
        this.targetMode = targetMode;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        ParsedArgs parsed = parseArgs(sender, args);
        if (parsed == null) {
            return true;
        }

        if (parsed.target == null) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("This command can only be used by players.");
                return true;
            }
            if (!player.hasPermission("rarutils.gamemode")) {
                player.sendMessage(TextUtil.parse("&cYou do not have permission."));
                return true;
            }
            GameMode mode = resolveMode(player.getGameMode(), parsed.multiplier);
            apply(player, sender, mode, label, parsed.multiplier);
            return true;
        }

        if (!canSetOther(sender)) {
            sender.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }
        apply(parsed.target, sender, targetMode, label, parsed.multiplier);
        return true;
    }

    private @Nullable ParsedArgs parseArgs(CommandSender sender, String[] args) {
        if (args.length == 0) {
            return new ParsedArgs(null, null);
        }
        if (args.length == 1) {
            Float multiplier = plugin.getGamemodeSpeedService().parseMultiplier(args[0]);
            if (multiplier != null) {
                return new ParsedArgs(null, multiplier);
            }
            Player target = PlayerMatchUtil.resolvePlayer(args[0]);
            if (target == null) {
                sendPlayerNotFound(sender, args[0]);
                return null;
            }
            return new ParsedArgs(target, null);
        }
        if (args.length == 2) {
            Player target = PlayerMatchUtil.resolvePlayer(args[0]);
            if (target == null) {
                sendPlayerNotFound(sender, args[0]);
                return null;
            }
            Float multiplier = plugin.getGamemodeSpeedService().parseMultiplier(args[1]);
            if (multiplier == null) {
                sender.sendMessage(TextUtil.parse("&cInvalid speed. Use values like &f2x&c, &f3x&c, or &f5x&c."));
                return null;
            }
            return new ParsedArgs(target, multiplier);
        }

        sender.sendMessage(TextUtil.parse("&cToo many arguments."));
        return null;
    }

    private void sendPlayerNotFound(CommandSender sender, String name) {
        if (PlayerMatchUtil.hasMultipleMatches(name)) {
            sender.sendMessage(TextUtil.parse("&cMultiple players match that name."));
        } else {
            MessageUtil.sendPlayerNotFound(sender, "&cPlayer not found");
        }
    }

    private void apply(Player target, CommandSender sender, GameMode mode, String label, @Nullable Float multiplier) {
        boolean staffGrant = isStaffGrant(sender, target);
        if (!staffGrant
                && plugin.getGamemodeAccessService() != null
                && !plugin.getGamemodeAccessService().canUse(target, mode)) {
            plugin.getGamemodeAccessService().deny(target, mode);
            return;
        }
        plugin.getGamemodeGrantService().apply(target, mode);
        plugin.getGamemodeSpeedService().apply(target, mode, multiplier);
        ConfigurationSection config = gamemodeSection();
        SoundUtil.play(target, config, "command");

        if (sender instanceof Player staff && !staff.equals(target)) {
            sendGrantMessages(config, mode, sender, target, multiplier);
        } else {
            sendGamemodeMessage(target, mode, config, multiplier);
        }

        if (plugin.getFeatureManager().isEnabled("staffhistory") && sender instanceof Player staff) {
            String detail = "Changed gamemode to " + mode.name().toLowerCase(Locale.ROOT);
            if (multiplier != null) {
                detail += " at " + plugin.getGamemodeSpeedService().formatMultiplier(multiplier) + " speed";
            }
            plugin.getStaffHistoryService().logStaffAction(
                    staff,
                    target,
                    "/" + label,
                    detail,
                    staffHistoryType(mode),
                    mode != GameMode.SPECTATOR
            );
        }
    }

    private GameMode resolveMode(GameMode current, @Nullable Float multiplier) {
        if (multiplier != null) {
            return targetMode;
        }
        if (current == targetMode) {
            return GameMode.SURVIVAL;
        }
        return targetMode;
    }

    private void sendGamemodeMessage(Player player, GameMode mode, ConfigurationSection config, @Nullable Float multiplier) {
        String prefix = config.getString("prefix", "&#55f629&lGAMEMODE &#888888▶");
        String messageKey = switch (mode) {
            case CREATIVE -> multiplier != null ? "messages.creative-speed" : "messages.creative";
            case SPECTATOR -> multiplier != null ? "messages.spectator-speed" : "messages.spectator";
            default -> multiplier != null ? "messages.survival-speed" : "messages.survival";
        };
        String body = config.getString(messageKey, "{prefix} &fGamemode updated.");
        if (multiplier != null) {
            body = body.replace("{speed}", plugin.getGamemodeSpeedService().formatMultiplier(multiplier));
        }
        MessageUtil.sendPrefixed(player, prefix, body, MessageDelivery.BOTH, null, modeReplacements(mode));
    }

    private static Map<String, String> modeReplacements(GameMode mode) {
        String colored = switch (mode) {
            case CREATIVE -> "&aCreative";
            case SPECTATOR -> "&aSpectator";
            default -> "&aSurvival";
        };
        return Map.of("%mode%", colored);
    }

    private void sendGrantMessages(ConfigurationSection config, GameMode mode, CommandSender sender, Player target,
            @Nullable Float multiplier) {
        String sectionKey = switch (mode) {
            case CREATIVE -> "creative-grant";
            case SPECTATOR -> "spectator-grant";
            default -> "survival-grant";
        };
        ConfigurationSection grant = config.getConfigurationSection(sectionKey);
        if (grant == null) {
            sendGamemodeMessage(target, mode, config, multiplier);
            return;
        }

        String prefix = grant.getString("prefix", config.getString("prefix", "&#55f629&lGAMEMODE &#888888▶"));
        String speedSuffix = multiplier != null
                ? " &7(" + plugin.getGamemodeSpeedService().formatMultiplier(multiplier) + ")"
                : "";
        MessageUtil.sendPrefixed(sender, prefix, grant.getString("granted-other", "{prefix} &fUpdated &a{player}")
                .replace("{player}", target.getName()) + speedSuffix);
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

    private boolean canSetOther(CommandSender sender) {
        if (!(sender instanceof Player)) {
            return true;
        }
        return sender.hasPermission("rarutils.gamemode.others")
                || sender.hasPermission("rarutils.gamemode");
    }

    private boolean isStaffGrant(CommandSender sender, Player target) {
        if (sender instanceof Player staff && staff.equals(target)) {
            return false;
        }
        return canSetOther(sender);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(speedSuggestions(args[0]));
            if (canSetOther(sender)) {
                options.addAll(PlayerMatchUtil.matchNames(args[0]));
            }
            return options;
        }
        if (args.length == 2 && canSetOther(sender)) {
            return speedSuggestions(args[1]);
        }
        return Collections.emptyList();
    }

    private List<String> speedSuggestions(String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> configured = gamemodeSection().getStringList("speed.suggestions");
        List<String> defaults = configured.isEmpty() ? List.of("2x", "3x", "5x") : configured;
        return defaults.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower))
                .toList();
    }

    private record ParsedArgs(@Nullable Player target, @Nullable Float multiplier) {
    }
}
