package net.rarsmp.rarutils.market.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class MarketCommand implements CommandExecutor {

    private final RarUtils plugin;

    public MarketCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        var config = plugin.getMarketConfig();
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, config, "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.market", label)) {
            MessageUtil.sendFeature(player, config, "no-permission");
            return true;
        }
        var gui = plugin.getMarketGuiService();
        if (gui != null) {
            gui.open(player);
        }
        return true;
    }
}
