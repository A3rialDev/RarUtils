package net.rarsmp.rarutils.economy.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class MoneyCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public MoneyCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.money", label)) {
            MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "no-permission");
            return true;
        }

        if (args.length >= 1) {
            showOther(player, args[0]);
            return true;
        }

        MessageUtil.sendFeature(player, plugin.getEconomyConfig(), "balance",
                "{balance}", plugin.getEconomyService().format(plugin.getEconomyService().getBalance(player)));
        return true;
    }

    private void showOther(Player viewer, String name) {
        Player online = PlayerMatchUtil.resolvePlayer(name);
        if (online != null) {
            sendOtherBalance(viewer, online.getName(), plugin.getEconomyService().getBalance(online));
            return;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(name);
        if (offline == null) {
            MessageUtil.sendPlayerNotFound(viewer, "&cPlayer not found");
            return;
        }
        plugin.getEconomyService().getRepository().loadBalance(offline.getUniqueId()).thenAccept(balance ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    if (balance.isEmpty()) {
                        MessageUtil.sendPlayerNotFound(viewer, "&cPlayer not found");
                        return;
                    }
                    sendOtherBalance(viewer, offline.getName() != null ? offline.getName() : name, balance.get());
                }));
    }

    private void sendOtherBalance(Player viewer, String targetName, double balance) {
        ConfigurationSection section = plugin.getEconomyConfig().getConfigurationSection("messages.balance-other");
        if (section != null) {
            MessageUtil.sendFeature(viewer, plugin.getEconomyConfig(), "balance-other",
                    "{player}", targetName,
                    "{balance}", plugin.getEconomyService().format(balance));
            return;
        }
        String prefix = plugin.getEconomyConfig().getString("prefix", "&#55f629&lMONEY &#888888▶");
        MessageUtil.sendPrefixed(viewer, prefix,
                "&f" + targetName + "'s balance: &a" + plugin.getEconomyService().format(balance));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
