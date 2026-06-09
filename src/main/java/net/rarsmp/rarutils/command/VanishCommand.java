package net.rarsmp.rarutils.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PluginMessages;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class VanishCommand implements CommandExecutor {

    private final RarUtils plugin;

    public VanishCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            PluginMessages.send(plugin, sender, "players-only");
            return true;
        }

        var config = plugin.getVanishConfig();
        String permission = config.getString("use-permission", "rarutils.vanish");
        if (!player.hasPermission(permission)) {
            PluginMessages.send(plugin, player, "no-permission");
            return true;
        }

        plugin.getVanishService().toggle(player);
        SoundUtil.play(player, config, "toggle");
        return true;
    }
}
