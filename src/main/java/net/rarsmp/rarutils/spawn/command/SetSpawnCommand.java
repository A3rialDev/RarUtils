package net.rarsmp.rarutils.spawn.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SetSpawnCommand implements CommandExecutor, TabCompleter {

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");

    private final RarUtils plugin;

    public SetSpawnCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSpawnConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.spawn.set")) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "no-permission");
            return true;
        }
        if (plugin.getSpawnRepository() == null) {
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("remove")) {
            if (args.length < 2) {
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "usage-setspawn");
                return true;
            }
            String removeName = args[1].toLowerCase(Locale.ROOT);
            if (plugin.getSpawnRepository().removeSpawnPoint(removeName)) {
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-removed", "{name}", removeName);
            } else {
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-not-found", "{spawn}", removeName);
            }
            return true;
        }

        String name = args.length == 0
                ? plugin.getSpawnRepository().nextPointId()
                : args[0].toLowerCase(Locale.ROOT);

        if (!VALID_NAME.matcher(name).matches()) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-invalid-name");
            return true;
        }

        plugin.getSpawnRepository().setSpawnPoint(player, name);
        MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "spawn-set",
                "{name}", name,
                "{world}", player.getWorld().getName());
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.spawn.set")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            options.add("remove");
            options.addAll(plugin.getSpawnTeleportService().getSpawnPointIds());
            return options.stream()
                    .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
            return plugin.getSpawnTeleportService().getSpawnPointIds().stream()
                    .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return Collections.emptyList();
    }
}
