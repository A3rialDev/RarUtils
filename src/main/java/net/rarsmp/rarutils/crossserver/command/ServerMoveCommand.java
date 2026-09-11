package net.rarsmp.rarutils.crossserver.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerMessages;
import net.rarsmp.rarutils.crossserver.CrossServerService;
import net.rarsmp.rarutils.crossserver.ServerAccess;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PluginMessages;
import org.bukkit.Bukkit;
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

public final class ServerMoveCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public ServerMoveCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                               @NotNull String label, @NotNull String[] args) {
        if (!ServerAccess.canMovePlayers(sender)) {
            if (sender instanceof Player player) {
                plugin.getCommandBlockerService().sendUnknownCommandFeedback(player);
            }
            return true;
        }
        if (args.length < 2) {
            PluginMessages.send(plugin, sender, "servermove-usage");
            return true;
        }

        CrossServerService service = plugin.getCrossServerService();
        if (service == null || !service.isCrossServerConfigured()) {
            PluginMessages.send(plugin, sender, "server-crossserver-disabled");
            return true;
        }

        String targetArg = args[0];
        String server = args[1];
        String display = service.resolveDisplayName(server);

        if ("*".equals(targetArg)) {
            List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
            for (Player player : players) {
                CrossServerMessages.sendTransferring(player, display);
                service.connectPlayer(player, server);
            }
            MessageUtil.sendPrefixed(sender, plugin.getMessagesConfig().getString("prefix", ""),
                    plugin.getMessagesConfig().getString("messages.servermove-all-success.message", "")
                            .replace("{count}", String.valueOf(players.size()))
                            .replace("{server}", display));
            return true;
        }

        Player target = Bukkit.getPlayerExact(targetArg);
        if (target == null) {
            PluginMessages.send(plugin, sender, "servermove-player-offline");
            return true;
        }

        CrossServerMessages.sendTransferring(target, display);
        service.connectPlayer(target, server);
        MessageUtil.sendPrefixed(sender, plugin.getMessagesConfig().getString("prefix", ""),
                plugin.getMessagesConfig().getString("messages.servermove-success.message", "")
                        .replace("{target}", target.getName())
                        .replace("{server}", display));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!ServerAccess.canMovePlayers(sender)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            options.add("*");
            for (Player player : Bukkit.getOnlinePlayers()) {
                options.add(player.getName());
            }
            return filter(options, args[0]);
        }
        if (args.length == 2) {
            return filter(plugin.getProxyServerNames(), args[1]);
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> options, String prefix) {
        String needle = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle)).toList();
    }
}
