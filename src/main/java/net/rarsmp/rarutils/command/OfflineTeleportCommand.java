package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.LastLocationService;
import net.rarsmp.rarutils.service.LastLocationService.LocationRecord;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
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

public final class OfflineTeleportCommand implements CommandExecutor, TabCompleter {

    private record TargetResult(String name, Location location, boolean offline) {}

    private final RarUtils plugin;
    private final LastLocationService lastLocationService;

    public OfflineTeleportCommand(RarUtils plugin) {
        this.plugin = plugin;
        this.lastLocationService = plugin.getLastLocationService();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission("rarutils.otp")) {
            player.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }

        FileConfiguration commands = plugin.getCommandsConfig();
        ConfigurationSection config = commands.getConfigurationSection("otp");
        if (config == null) {
            config = commands;
        }

        if (args.length == 0) {
            sendUsage(player, config);
            return true;
        }

        // /otp <player>  →  teleport self to that player
        if (args.length == 1) {
            TargetResult target = resolveTarget(player, config, args[0]);
            if (target == null) {
                return true;
            }
            player.teleport(target.location());
            SoundUtil.play(player, config, "command");
            String msgKey = target.offline() ? "messages.to-player-offline" : "messages.to-player";
            sendMessage(player, config, config.getString(msgKey, defaultToPlayer(target.offline()))
                    .replace("{player}", target.name()));
            logAction(player, player, "/otp", target.offline()
                    ? "Teleported to " + target.name() + "'s last location"
                    : "Teleported to " + target.name());
            return true;
        }

        // /otp <source> <destination>  or  /otp <source> to <destination>
        if (args.length == 2 || (args.length == 3 && args[1].equalsIgnoreCase("to"))) {
            if (!player.hasPermission("rarutils.otp.others")) {
                sendMessage(player, config, config.getString("messages.no-permission-others",
                        "{prefix} &cYou do not have permission to teleport other players."));
                return true;
            }

            int destinationIndex = args.length == 2 ? 1 : 2;
            Player source = resolveOnlinePlayer(player, config, args[0]);
            if (source == null) {
                return true;
            }
            TargetResult destination = resolveTarget(player, config, args[destinationIndex]);
            if (destination == null) {
                return true;
            }

            source.teleport(destination.location());
            SoundUtil.play(source, config, "command");
            String staffMsgKey = destination.offline() ? "messages.player-to-player-offline" : "messages.player-to-player";
            sendMessage(player, config, config.getString(staffMsgKey, defaultPlayerToPlayer(destination.offline()))
                    .replace("{player}", source.getName())
                    .replace("{destination}", destination.name()));
            if (!source.equals(player)) {
                String targetMsgKey = destination.offline() ? "messages.player-to-player-target-offline" : "messages.player-to-player-target";
                sendMessage(source, config, config.getString(targetMsgKey, defaultPlayerToPlayerTarget(destination.offline()))
                        .replace("{destination}", destination.name()));
            }
            logAction(player, source, "/otp", destination.offline()
                    ? "Teleported to " + destination.name() + "'s last location"
                    : "Teleported to " + destination.name());
            return true;
        }

        // /otp <x> <y> <z> [world]
        if (args.length >= 3) {
            try {
                double x = Double.parseDouble(args[0]);
                double y = Double.parseDouble(args[1]);
                double z = Double.parseDouble(args[2]);

                World world = player.getWorld();
                if (args.length >= 4) {
                    world = resolveWorld(config, args[3]);
                    if (world == null) {
                        sendMessage(player, config, config.getString("messages.invalid-world", "{prefix} &cInvalid world."));
                        return true;
                    }
                }

                Location location = new Location(world, x, y, z, player.getLocation().getYaw(), player.getLocation().getPitch());
                player.teleport(location);
                SoundUtil.play(player, config, "command");

                if (args.length >= 4) {
                    sendMessage(player, config, config.getString("messages.to-coords-world",
                                    "{prefix} &fTeleported to &a{x}&7, &a{y}&7, &a{z} &fin &a{world}")
                            .replace("{x}", formatCoord(x))
                            .replace("{y}", formatCoord(y))
                            .replace("{z}", formatCoord(z))
                            .replace("{world}", world.getName()));
                } else {
                    sendMessage(player, config, config.getString("messages.to-coords",
                                    "{prefix} &fTeleported to &a{x}&7, &a{y}&7, &a{z}")
                            .replace("{x}", formatCoord(x))
                            .replace("{y}", formatCoord(y))
                            .replace("{z}", formatCoord(z)));
                }
                logAction(player, player, "/otp",
                        "Teleported to " + formatCoord(x) + ", " + formatCoord(y) + ", " + formatCoord(z)
                                + (args.length >= 4 ? " in " + world.getName() : ""));
                return true;
            } catch (NumberFormatException ignored) {
                sendMessage(player, config, config.getString("messages.invalid-coords", "{prefix} &cInvalid coordinates."));
                return true;
            }
        }

        sendUsage(player, config);
        return true;
    }

    private @Nullable TargetResult resolveTarget(Player sender, ConfigurationSection config, String input) {
        // Try online first
        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            sendMessage(sender, config, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            return null;
        }
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return new TargetResult(online.getName(), online.getLocation(), false);
        }

        // Try offline
        if (lastLocationService.hasMultipleOfflineMatches(input)) {
            sendMessage(sender, config, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            return null;
        }
        LocationRecord record = lastLocationService.getLastLocation(input);
        if (record != null) {
            Location loc = record.toLocation();
            if (loc == null) {
                sendMessage(sender, config, config.getString("messages.world-not-loaded", "{prefix} &cTheir world is not loaded."));
                return null;
            }
            return new TargetResult(record.name(), loc, true);
        }

        sendMessage(sender, config, config.getString("messages.player-not-found", "{prefix} &cPlayer not found."));
        return null;
    }

    private @Nullable Player resolveOnlinePlayer(Player sender, ConfigurationSection config, String input) {
        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            sendMessage(sender, config, config.getString("messages.multiple-players", "{prefix} &cMultiple players match that name."));
            return null;
        }
        Player target = PlayerMatchUtil.resolvePlayer(input);
        if (target == null) {
            sendMessage(sender, config, config.getString("messages.source-not-online", "{prefix} &cSource player must be online."));
            return null;
        }
        return target;
    }

    private void logAction(Player staff, Player target, String command, String detail) {
        if (plugin.getFeatureManager().isEnabled("staffhistory")) {
            plugin.getStaffHistoryService().logStaffAction(staff, target, command, detail, StaffHistoryType.TELEPORT, true);
        }
    }

    private void sendUsage(Player player, ConfigurationSection config) {
        sendMessage(player, config, config.getString("messages.usage",
                "{prefix} &fUsage: &7/otp &a<player> &8| &7/otp &a<player> <player> &8| &7/otp &a<x> <y> <z> [world]"));
    }

    private World resolveWorld(ConfigurationSection config, String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "nether", "world_nether" -> Bukkit.getWorld(config.getString("worlds.nether", "world_nether"));
            case "end", "world_the_end" -> Bukkit.getWorld(config.getString("worlds.end", "world_the_end"));
            default -> Bukkit.getWorld(input);
        };
    }

    private void sendMessage(Player player, ConfigurationSection config, String body) {
        String prefix = config.getString("prefix", "&#ffaa55&lOTP &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body);
    }

    private String formatCoord(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    private static String defaultToPlayer(boolean offline) {
        return offline ? "{prefix} &fTeleported to &a{player}'s &flast location" : "{prefix} &fTeleported to &a{player}";
    }

    private static String defaultPlayerToPlayer(boolean offline) {
        return offline ? "{prefix} &fTeleported &a{player} &fto &a{destination}'s &flast location"
                : "{prefix} &fTeleported &a{player} &fto &a{destination}";
    }

    private static String defaultPlayerToPlayerTarget(boolean offline) {
        return offline ? "{prefix} &fYou were teleported to &a{destination}'s &flast location"
                : "{prefix} &fYou were teleported to &a{destination}";
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 || args.length == 2) {
            return combinedNames(args[args.length - 1]);
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("to")) {
            return combinedNames(args[2]);
        }
        if (args.length == 4) {
            return List.of("nether", "end");
        }
        return Collections.emptyList();
    }

    private List<String> combinedNames(String input) {
        List<String> completions = new ArrayList<>(PlayerMatchUtil.matchNames(input));
        for (String name : lastLocationService.matchNames(input)) {
            if (!completions.contains(name)) {
                completions.add(name);
            }
        }
        return completions;
    }
}
