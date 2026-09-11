package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class SpawnCommand implements CommandExecutor, TabCompleter {

    private static final String SPAWN_GUI_KEY = "spawn-gui";

    private final RarUtils plugin;

    public SpawnCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        FileConfiguration config = plugin.getSpawnConfig();

        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, config, "player-only");
            return true;
        }

        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.spawn", label)) {
            MessageUtil.sendFeature(player, config, "no-permission");
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("gui")) {
            if (args.length == 1) {
                boolean enabled = isSpawnGuiEnabled(player, config);
                MessageUtil.sendFeature(player, config, enabled ? "gui-status-on" : "gui-status-off");
                return true;
            }
            return handleGuiToggle(player, args[1], config);
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("remove")) {
            if (!player.hasPermission("rarutils.spawn.set")) {
                MessageUtil.sendFeature(player, config, "no-permission");
                return true;
            }
            if (args.length < 2) {
                MessageUtil.sendFeature(player, config, "usage-setspawn-remove");
                return true;
            }
            if (plugin.getSpawnRepository() == null) {
                return true;
            }
            String removeName = args[1].toLowerCase(Locale.ROOT);
            if (plugin.getSpawnRepository().removeSpawnPoint(removeName)) {
                MessageUtil.sendFeature(player, config, "spawn-removed", "{name}", removeName);
            } else {
                MessageUtil.sendFeature(player, config, "spawn-not-found", "{spawn}", removeName);
            }
            return true;
        }

        if (args.length == 0) {
            if (plugin.getDuelSpectatorService() != null
                    && plugin.getDuelSpectatorService().releaseToSpawn(player)) {
                return true;
            }
            if (plugin.getDuelSpectatorService() != null
                    && plugin.getDuelSpectatorService().finishLootPhaseEarly(player)) {
                return true;
            }
            if (isSpawnGuiEnabled(player, config)) {
                plugin.getSpawnGuiService().open(player);
            } else {
                plugin.getSpawnTeleportService().teleportToDefault(player);
            }
            return true;
        }

        String pointId = args[0];
        if (!plugin.getSpawnTeleportService().isValidPoint(pointId)) {
            MessageUtil.sendFeature(player, config, "spawn-not-found", "{spawn}", pointId);
            return true;
        }

        plugin.getSpawnTeleportService().teleportToPoint(player, pointId);
        return true;
    }

    private boolean handleGuiToggle(Player player, String toggle, FileConfiguration config) {
        Boolean enabled = parseToggle(toggle);
        if (enabled == null) {
            MessageUtil.sendUsage(player, config, "gui-usage");
            return true;
        }
        plugin.getPlayerSettingsService().setEnabled(player, SPAWN_GUI_KEY, enabled);
        MessageUtil.sendFeature(player, config, enabled ? "gui-enabled" : "gui-disabled");
        return true;
    }

    private boolean isSpawnGuiEnabled(Player player, FileConfiguration config) {
        return plugin.getPlayerSettingsService().getBooleanOrDefault(
                player,
                SPAWN_GUI_KEY,
                config.getBoolean("teleport.open-gui-on-command", false));
    }

    private @Nullable Boolean parseToggle(String input) {
        return switch (input.toLowerCase(Locale.ROOT)) {
            case "on", "true", "enable", "enabled" -> true;
            case "off", "false", "disable", "disabled" -> false;
            default -> null;
        };
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.spawn")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>();
            if ("gui".startsWith(prefix)) {
                options.add("gui");
            }
            if (sender.hasPermission("rarutils.spawn.set") && "remove".startsWith(prefix)) {
                options.add("remove");
            }
            plugin.getSpawnTeleportService().getSpawnPointIds().stream()
                    .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .forEach(options::add);
            return options;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remove") && sender.hasPermission("rarutils.spawn.set")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return plugin.getSpawnTeleportService().getSpawnPointIds().stream()
                    .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gui")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> options = new ArrayList<>();
            if ("on".startsWith(prefix)) {
                options.add("on");
            }
            if ("off".startsWith(prefix)) {
                options.add("off");
            }
            return options;
        }
        return Collections.emptyList();
    }
}
