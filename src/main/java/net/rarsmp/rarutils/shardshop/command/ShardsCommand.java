package net.rarsmp.rarutils.shardshop.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ShardsCommand implements CommandExecutor {

    private final RarUtils plugin;

    public ShardsCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getShardshopConfig(), "player-only");
            return true;
        }
        long shards = plugin.getShardBalanceService().getBalance(player);
        MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "shard-balance",
                "{shards}", plugin.getShardBalanceService().format(shards));
        return true;
    }
}
