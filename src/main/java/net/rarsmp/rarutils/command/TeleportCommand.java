package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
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

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class TeleportCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public TeleportCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission("rarutils.teleport")) {
            player.sendMessage(TextUtil.parse("&cYou do not have permission."));
            return true;
        }
        FileConfiguration commands = plugin.getCommandsConfig();
        ConfigurationSection config = commands.getConfigurationSection("teleport");
        if (config == null) {
            config = commands;
        }

        if (args.length == 0) {
            sendUsage(player, config);
            return true;
        }

        if (args.length == 1) {
            Player target = resolvePlayer(player, config, args[0]);
            if (target == null) {
                return true;
            }
            player.teleport(target);
            SoundUtil.play(player, config, "command");
            sendMessage(player, config, config.getString("messages.to-player", "{prefix} &fTeleported to &a{player}")
                    .replace("{player}", target.getName()));
            logTeleport(player, player, "/tp", "Teleported to " + target.getName());
            return true;
        }

        if (args.length == 2 || (args.length == 3 && args[1].equalsIgnoreCase("to"))) {
            if (!player.hasPermission("rarutils.teleport.others")) {
                sendMessage(player, config, config.getString("messages.no-permission-others",
                        "{prefix} &cYou do not have permission to teleport other players."));
                return true;
            }

            int destinationIndex = args.length == 2 ? 1 : 2;
            Player source = resolvePlayer(player, config, args[0]);
            if (source == null) {
                return true;
            }
            Player destination = resolvePlayer(player, config, args[destinationIndex]);
            if (destination == null) {
                return true;
            }

            source.teleport(destination);
            SoundUtil.play(source, config, "command");
            sendMessage(player, config, config.getString("messages.player-to-player",
                            "{prefix} &fTeleported &a{player} &fto &a{destination}")
                    .replace("{player}", source.getName())
                    .replace("{destination}", destination.getName()));
            if (!source.equals(player)) {
                sendMessage(source, config, config.getString("messages.player-to-player-target",
                                "{prefix} &fYou were teleported to &a{destination}")
                        .replace("{destination}", destination.getName()));
            }
            logTeleport(player, source, "/tp", "Teleported to " + destination.getName());
            return true;
        }

        // /tp <player> <x> <y> <z> [world] — teleport another player to coordinates
        if (args.length >= 4 && !isNumeric(args[0]) && isNumeric(args[1]) && isNumeric(args[2]) && isNumeric(args[3])) {
            if (!player.hasPermission("rarutils.teleport.others")) {
                sendMessage(player, config, config.getString("messages.no-permission-others",
                        "{prefix} &cYou do not have permission to teleport other players."));
                return true;
            }
            Player target = resolvePlayer(player, config, args[0]);
            if (target == null) {
                return true;
            }
            double x = Double.parseDouble(args[1]);
            double y = Double.parseDouble(args[2]);
            double z = Double.parseDouble(args[3]);
            World world = target.getWorld();
            if (args.length >= 5) {
                world = resolveWorld(config, args[4]);
                if (world == null) {
                    sendMessage(player, config, config.getString("messages.invalid-world", "{prefix} &cInvalid world."));
                    return true;
                }
            }
            Location location = new Location(world, x, y, z, target.getLocation().getYaw(), target.getLocation().getPitch());
            target.teleport(location);
            SoundUtil.play(target, config, "command");
            String coords = formatCoord(x) + ", " + formatCoord(y) + ", " + formatCoord(z);
            sendMessage(player, config, config.getString("messages.player-to-coords",
                            "{prefix} &fTeleported &a{player} &fto &a{coords} &fin &a{world}")
                    .replace("{player}", target.getName())
                    .replace("{coords}", coords)
                    .replace("{world}", world.getName()));
            if (!target.equals(player)) {
                sendMessage(target, config, config.getString("messages.player-to-coords-target",
                                "{prefix} &fYou were teleported to &a{coords}")
                        .replace("{coords}", coords));
            }
            logTeleport(player, target, "/tp", "Teleported to " + coords + " in " + world.getName());
            return true;
        }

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
                    logTeleport(player, player, "/tp",
                            "Teleported to " + formatCoord(x) + ", " + formatCoord(y) + ", " + formatCoord(z) + " in " + world.getName());
                } else {
                    sendMessage(player, config, config.getString("messages.to-coords",
                                    "{prefix} &fTeleported to &a{x}&7, &a{y}&7, &a{z}")
                            .replace("{x}", formatCoord(x))
                            .replace("{y}", formatCoord(y))
                            .replace("{z}", formatCoord(z)));
                    logTeleport(player, player, "/tp",
                            "Teleported to " + formatCoord(x) + ", " + formatCoord(y) + ", " + formatCoord(z));
                }
                return true;
            } catch (NumberFormatException exception) {
                sendMessage(player, config, config.getString("messages.invalid-coords", "{prefix} &cInvalid coordinates."));
                return true;
            }
        }

        sendUsage(player, config);
        return true;
    }

    private Player resolvePlayer(Player sender, ConfigurationSection config, String input) {
        Player target = PlayerMatchUtil.resolvePlayer(input);
        if (target == null) {
            if (PlayerMatchUtil.hasMultipleMatches(input)) {
                sendMessage(sender, config, config.getString("messages.multiple-players",
                        "{prefix} &cMultiple players match that name."));
            } else {
                sendMessage(sender, config, config.getString("messages.player-not-found", "{prefix} &cPlayer not found."));
            }
            return null;
        }
        return target;
    }

    private void logTeleport(Player staff, Player target, String command, String detail) {
        if (plugin.getFeatureManager().isEnabled("staffhistory")) {
            plugin.getStaffHistoryService().logStaffAction(staff, target, command, detail, StaffHistoryType.TELEPORT, true);
        }
    }

    private void sendUsage(Player player, ConfigurationSection config) {
        sendMessage(player, config, config.getString("messages.usage",
                "{prefix} &fUsage: &7/tp &a<player> &8| &7/tp &a<player> <player> &8| &7/tp &a[player] <x> <y> <z> [overworld|nether|end]"));
    }

    private World resolveWorld(ConfigurationSection config, String input) {
        String normalized = input.toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "overworld", "world" -> Bukkit.getWorld(config.getString("worlds.overworld", "world"));
            case "nether", "world_nether" -> Bukkit.getWorld(config.getString("worlds.nether", "world_nether"));
            case "end", "world_the_end" -> Bukkit.getWorld(config.getString("worlds.end", "world_the_end"));
            default -> Bukkit.getWorld(input);
        };
    }

    private static boolean isNumeric(String input) {
        try {
            Double.parseDouble(input);
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private void sendMessage(Player player, ConfigurationSection config, String body) {
        String prefix = config.getString("prefix", "&#2ba9fb&lTELEPORT &#888888▶");
        MessageUtil.sendPrefixed(player, prefix, body);
    }

    private String formatCoord(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 || args.length == 2) {
            return PlayerMatchUtil.matchNames(args[args.length - 1]);
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("to")) {
            return PlayerMatchUtil.matchNames(args[2]);
        }
        if (args.length == 4 && isNumeric(args[0])) {
            return List.of("overworld", "nether", "end");
        }
        if (args.length == 5 && !isNumeric(args[0])) {
            return List.of("overworld", "nether", "end");
        }
        return Collections.emptyList();
    }
}
