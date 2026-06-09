package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerRepository;
import net.rarsmp.rarutils.crossserver.CrossServerMessages;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.util.PluginMessages;
import net.rarsmp.rarutils.util.TextUtil;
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
import java.util.concurrent.TimeUnit;

public final class RarUtilsReloadCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public RarUtilsReloadCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.reload")) {
            PluginMessages.send(plugin, sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            PluginMessages.send(plugin, sender, "rarutils-usage");
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> handleReload(sender);
            case "move" -> handleMove(sender, args);
            case "state" -> handleState(sender);
            case "crossserver" -> handleCrossServer(sender, args);
            default -> {
                PluginMessages.send(plugin, sender, "rarutils-usage");
                yield true;
            }
        };
    }

    private boolean handleReload(CommandSender sender) {
        plugin.reloadConfig();
        plugin.reloadPluginConfigs();
        PluginMessages.send(plugin, sender, "reload-success");
        return true;
    }

    private boolean handleMove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            PluginMessages.send(plugin, sender, "move-usage");
            return true;
        }
        String target = args[1];
        var service = plugin.getCrossServerService();
        if (service == null) {
            sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "") + " &cCross-server is disabled."));
            return true;
        }

        if (sender instanceof Player player) {
            if (!service.isCrossServerConfigured()) {
                sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "") + " &cCross-server database is not configured."));
                return true;
            }
            CrossServerMessages.sendTransferring(player, service.resolveDisplayName(target));
            service.connectPlayer(player, target);
            return true;
        }

        service.setRuntimeServerName(target);
        sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                + " &aThis backend now reports as &f" + target + "&a."));
        return true;
    }

    private boolean handleState(CommandSender sender) {
        var service = plugin.getCrossServerService();
        if (service == null || !service.getRepository().isConnected()) {
            sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                    + " &cCross-server database is not connected."));
            return true;
        }

        service.getRepository().listServers().thenAccept(states ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                            + " &7Cross-server registry (&f" + service.currentServerName() + "&7 is this backend):"));
                    if (states.isEmpty()) {
                        sender.sendMessage(TextUtil.parse(" &8- &7No servers registered yet."));
                        return;
                    }
                    long aliveMs = TimeUnit.MINUTES.toMillis(2);
                    for (CrossServerRepository.ServerState state : states) {
                        boolean alive = state.isAlive(aliveMs);
                        String status = alive ? "&#55FF55online" : "&#FF5555offline";
                        String display = service.resolveDisplayName(state.serverId());
                        sender.sendMessage(TextUtil.parse(" &8- &f" + state.serverId()
                                + " &7(" + display + ") &8— " + status
                                + " &7v" + (state.pluginVersion() == null ? "?" : state.pluginVersion())));
                    }
                }));
        return true;
    }

    private boolean handleCrossServer(CommandSender sender, String[] args) {
        if (!sender.hasPermission("rarutils.crossserver.toggle") && !sender.hasPermission("rarutils.reload")) {
            PluginMessages.send(plugin, sender, "no-permission");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                    + " &cUsage: /rarutils crossserver <on|off|status>"));
            return true;
        }

        return switch (args[1].toLowerCase(Locale.ROOT)) {
            case "on", "enable", "true" -> setCrossServer(sender, true);
            case "off", "disable", "false" -> setCrossServer(sender, false);
            case "status" -> {
                sendCrossServerStatus(sender);
                yield true;
            }
            default -> {
                sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                        + " &cUsage: /rarutils crossserver <on|off|status>"));
                yield true;
            }
        };
    }

    private boolean setCrossServer(CommandSender sender, boolean enabled) {
        try {
            plugin.getDatabaseService().setCrossServerEnabled(enabled);
            plugin.restartCrossServerServices();
            String state = enabled ? "&#55FF55enabled" : "&#FF5555disabled";
            sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                    + " &7Cross-server is now " + state + "&7."));
            return true;
        } catch (Exception ex) {
            sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "")
                    + " &cFailed to update cross-server setting: &f" + ex.getMessage()));
            return true;
        }
    }

    private void sendCrossServerStatus(CommandSender sender) {
        boolean feature = plugin.getFeatureManager().isEnabled("crossserver");
        boolean config = plugin.getDatabaseService().getConfig().getBoolean("cross-server.enabled", false);
        boolean active = plugin.getDatabaseService().isCrossServerEnabled();
        RedisService redis = plugin.getRedisService();
        boolean redisUp = redis != null && redis.isConnected();
        String serverName = plugin.getDatabaseService().getServerName();

        sender.sendMessage(TextUtil.parse(plugin.getMessagesConfig().getString("prefix", "") + " &7Cross-server status:"));
        sender.sendMessage(TextUtil.parse(" &8- &7Feature flag: " + (feature ? "&#55FF55on" : "&#FF5555off")));
        sender.sendMessage(TextUtil.parse(" &8- &7database.yml: " + (config ? "&#55FF55enabled" : "&#FF5555disabled")));
        sender.sendMessage(TextUtil.parse(" &8- &7Effective: " + (active ? "&#55FF55active" : "&#FF5555inactive")));
        sender.sendMessage(TextUtil.parse(" &8- &7Redis: " + (redisUp ? "&#55FF55connected" : "&#FF5555offline/fallback")));
        sender.sendMessage(TextUtil.parse(" &8- &7Server name: &f" + (serverName == null || serverName.isBlank() ? "not set" : serverName)));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.reload")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filter(List.of("reload", "move", "state", "crossserver"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("move")) {
            List<String> servers = new ArrayList<>(plugin.getProxyServerNames());
            if (plugin.getCrossServerService() != null) {
                servers.add(plugin.getCrossServerService().currentServerName());
            }
            return filter(servers.stream().distinct().toList(), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("crossserver")) {
            return filter(List.of("on", "off", "status"), args[1]);
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> options, String prefix) {
        String needle = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(needle)).toList();
    }
}
