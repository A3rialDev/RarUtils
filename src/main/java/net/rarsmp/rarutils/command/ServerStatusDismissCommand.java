package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ServerStatusDismissCommand implements CommandExecutor {

    private final RarUtils plugin;

    public ServerStatusDismissCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (plugin.getServerStatusMonitorService() != null) {
            plugin.getServerStatusMonitorService().dismiss(player);
        }
        return true;
    }
}
