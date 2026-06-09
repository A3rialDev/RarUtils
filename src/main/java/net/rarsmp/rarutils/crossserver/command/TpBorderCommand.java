package net.rarsmp.rarutils.crossserver.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.BorderDirection;
import net.rarsmp.rarutils.util.PluginMessages;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Location;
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

public final class TpBorderCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public TpBorderCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if (!player.isOp() && !player.hasPermission("rarutils.tpborder")) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }
        var service = plugin.getCrossServerService();
        if (service == null || !service.isBorderEnabled()) {
            player.sendMessage("Cross-server border is disabled.");
            return true;
        }

        BorderDirection direction = BorderDirection.NORTH;
        if (args.length >= 1) {
            direction = parseDirection(args[0]);
            if (direction == null) {
                player.sendMessage("Usage: /tpborder [north|east|south|west]");
                return true;
            }
        }

        Location target = service.borderEdgeLocation(direction, service.borderSettings());
        if (target == null) {
            player.sendMessage("Border world is not loaded.");
            return true;
        }
        player.teleport(target);
        SoundUtil.play(player, plugin.getCrossServerConfig(), "success");
        return true;
    }

    private BorderDirection parseDirection(String input) {
        return switch (input.toLowerCase(Locale.ROOT)) {
            case "north", "n" -> BorderDirection.NORTH;
            case "south", "s" -> BorderDirection.SOUTH;
            case "east", "e" -> BorderDirection.EAST;
            case "west", "w" -> BorderDirection.WEST;
            default -> null;
        };
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("north", "east", "south", "west");
        }
        return Collections.emptyList();
    }
}
