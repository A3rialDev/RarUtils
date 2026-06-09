package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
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

public final class AdminCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public AdminCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }
        if (args.length == 0 || !args[0].equalsIgnoreCase("settings")) {
            sender.sendMessage("Usage: /admin settings | /adminsettings");
            return true;
        }
        if (!player.hasPermission("rarutils.admin.settings")) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }
        plugin.getAdminSettingsGuiService().open(player);
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("settings");
        }
        return Collections.emptyList();
    }
}
