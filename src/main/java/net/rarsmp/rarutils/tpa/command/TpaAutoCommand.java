package net.rarsmp.rarutils.tpa.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class TpaAutoCommand implements CommandExecutor {

    private final RarUtils plugin;

    public TpaAutoCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getTpaConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.tpauto")) {
            MessageUtil.sendFeature(player, plugin.getTpaConfig(), "no-permission");
            return true;
        }

        boolean enabled = !plugin.getTpaRequestService().getAutoAccept(player.getUniqueId());
        plugin.getTpaRequestService().toggleAutoAccept(player, enabled);
        MessageUtil.sendFeature(player, plugin.getTpaConfig(), enabled ? "tpauto-enabled" : "tpauto-disabled");
        return true;
    }
}
