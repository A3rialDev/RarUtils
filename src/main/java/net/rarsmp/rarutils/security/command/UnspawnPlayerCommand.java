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
import java.util.Locale;

public final class UnspawnPlayerCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public UnspawnPlayerCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSecurityConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.spawnplayer")) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "no-permission");
            return true;
        }
        if (args.length < 1 || !args[0].equalsIgnoreCase("all")) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-unspawn-usage");
            return true;
        }

        double radius = plugin.getSecurityConfig().getDouble("spawn-player.clear-radius", 48.0);
        int removed = plugin.getSpawnPlayerDecoyService().clearNear(player, radius);
        if (removed <= 0) {
            MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-unspawn-none");
            return true;
        }
        MessageUtil.sendFeature(player, plugin.getSecurityConfig(), "decoy-unspawned",
                "{count}", String.valueOf(removed));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            if ("all".startsWith(prefix)) {
                return List.of("all");
            }
        }
        return Collections.emptyList();
    }
}
