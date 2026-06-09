package net.rarsmp.rarutils.warp.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class WarpsCommand implements CommandExecutor {

    private final RarUtils plugin;

    public WarpsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getWarpsConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.warps")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission");
            return true;
        }

        if (plugin.getWarpsConfig().getBoolean("gui.enabled", false)) {
            if (plugin.getWarpService().getWarps().isEmpty()) {
                MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-warps");
                return true;
            }
            plugin.getWarpGuiService().open(player);
            return true;
        }

        WarpCommand.listWarps(player, plugin);
        return true;
    }
}
