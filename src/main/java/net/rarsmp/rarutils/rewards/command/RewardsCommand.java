package net.rarsmp.rarutils.rewards.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class RewardsCommand implements CommandExecutor {

    private final RarUtils plugin;

    public RewardsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getRewardsConfig(), "player-only");
            return true;
        }
        if (plugin.getRewardsGuiService() == null) {
            return true;
        }
        plugin.getRewardsGuiService().openMain(player);
        return true;
    }
}
