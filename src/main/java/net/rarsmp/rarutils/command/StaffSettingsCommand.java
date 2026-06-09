package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PluginMessages;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class StaffSettingsCommand implements CommandExecutor {

    private final RarUtils plugin;

    public StaffSettingsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }
        if (!player.hasPermission("rarutils.staffsettings")) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }
        plugin.getStaffSettingsGuiService().open(player);
        return true;
    }
}
