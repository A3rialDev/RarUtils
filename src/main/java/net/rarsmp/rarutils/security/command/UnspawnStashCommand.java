package net.rarsmp.rarutils.security.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class UnspawnStashCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public UnspawnStashCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSecurityConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.spawnstash")) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "no-permission");
            return true;
        }

        if (args.length == 0 || !args[0].equalsIgnoreCase("all")) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "stash-unspawn-usage");
            return true;
        }

        int radius = plugin.getSecurityConfig().getInt("spawn-stash.clear-radius", 48);
        int removed = plugin.getSpawnStashService().clearNear(player, radius);
        if (removed == 0) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "stash-unspawn-none");
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "stash-unspawned",
                "{count}", String.valueOf(removed));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("all");
        }
        return Collections.emptyList();
    }
}
