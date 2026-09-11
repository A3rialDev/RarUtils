package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PluginMessages;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class SfmodeCommand implements CommandExecutor {

    private final RarUtils plugin;

    public SfmodeCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }

        String permission = plugin.getSfmodeConfig().getString("use-permission", "rarutils.owner.sfmode");
        if (!player.hasPermission(permission)) {
            net.rarsmp.rarutils.util.MessageUtil.sendFeature(player, plugin.getSfmodeConfig(), "no-permission");
            return true;
        }

        plugin.getSfmodeService().toggle(player);
        return true;
    }
}
