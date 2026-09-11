package net.rarsmp.rarutils.crossserver.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerMessages;
import net.rarsmp.rarutils.crossserver.CrossServerService;
import net.rarsmp.rarutils.crossserver.ServerAccess;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PluginMessages;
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

public final class ServerCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public ServerCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                               @NotNull String label, @NotNull String[] args) {
        if (!ServerAccess.canUseServer(sender)) {
            if (sender instanceof Player player) {
                plugin.getCommandBlockerService().sendUnknownCommandFeedback(player);
            }
            return true;
        }
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }
        if (args.length < 1) {
            PluginMessages.send(plugin, sender, "server-usage");
            return true;
        }

        CrossServerService service = plugin.getCrossServerService();
        if (service == null || !service.isCrossServerConfigured()) {
            PluginMessages.send(plugin, player, "server-crossserver-disabled");
            return true;
        }

        String target = args[0];
        CrossServerMessages.sendTransferring(player, service.resolveDisplayName(target));
        service.connectPlayer(player, target);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!ServerAccess.canUseServer(sender)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filter(plugin.getProxyServerNames(), args[0]);
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> options, String prefix) {
        String needle = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle)).toList();
    }
}
