package net.rarsmp.rarutils.spawner.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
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

public final class ClearSpawnersCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public ClearSpawnersCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSpawnersConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.spawners.clear")) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "no-permission");
            return true;
        }
        if (args.length != 1 || (!args[0].equalsIgnoreCase("remove") && !args[0].equalsIgnoreCase("all"))) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "clear-usage");
            return true;
        }

        int cleared = plugin.getSpawnerService().clearNearby(player);
        if (cleared <= 0) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "clear-none");
            SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "clear-success",
                "{count}", String.valueOf(cleared));
        SoundUtil.play(player, plugin.getSpawnersConfig(), "success");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.spawners.clear")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return List.of("remove", "all");
        }
        return Collections.emptyList();
    }
}
