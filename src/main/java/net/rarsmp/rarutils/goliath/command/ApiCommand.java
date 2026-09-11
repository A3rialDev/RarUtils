package net.rarsmp.rarutils.goliath.command;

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

public final class ApiCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public ApiCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getGoliathConfig(), "player-only");
            return true;
        }
        if (plugin.getGoliathService() == null) {
            player.sendMessage("Goliath integration is disabled.");
            return true;
        }

        if (args.length == 0) {
            plugin.getGoliathService().requestToken(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("regenerate".equals(sub)) {
            plugin.getGoliathService().regenerateToken(player);
            return true;
        }
        if ("revoke".equals(sub)) {
            plugin.getGoliathService().revokeToken(player);
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getGoliathConfig(), "usage");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("regenerate", "revoke").stream()
                    .filter(option -> option.startsWith(prefix))
                    .toList();
        }
        return Collections.emptyList();
    }
}
