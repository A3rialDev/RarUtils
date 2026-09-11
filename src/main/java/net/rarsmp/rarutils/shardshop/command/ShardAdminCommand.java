package net.rarsmp.rarutils.shardshop.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ShardAdminCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public ShardAdminCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {

        String prefix = plugin.getShardshopConfig().getString("prefix", "&#b347ff&lSHARDS &#888888▶");

        if (!sender.hasPermission("rarutils.shards.admin")) {
            sender.sendMessage(TextUtil.parse(prefix + " &#FF5555You do not have permission."));
            return true;
        }

        // /shard set <player> <amount>
        // /shard give <player> <amount>
        // /shard take <player> <amount>
        // /shard check <player>
        if (args.length < 2) {
            sender.sendMessage(TextUtil.parse(prefix + " &#AAAAAAUsage: &#b347ff/shard &#FFFFFF<set|give|take|check> <player> [amount]"));
            return true;
        }

        String sub = args[0].toLowerCase();

        if (sub.equals("check")) {
            Player target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(TextUtil.parse(prefix + " &#FF5555Player &#FFFFFF" + args[1] + " &#FF5555not found."));
                return true;
            }
            ShardBalanceService svc = plugin.getShardBalanceService();
            long bal = svc == null ? 0L : svc.getBalance(target);
            String formatted = svc != null ? svc.format(bal) : String.valueOf(bal);
            sender.sendMessage(TextUtil.parse(prefix + " &#FFFFFF" + target.getName()
                    + " &#AAAAAAhas &#b347ff" + formatted + " &#AAAAAAshards."));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(TextUtil.parse(prefix + " &#AAAAAAUsage: &#b347ff/shard &#FFFFFF<set|give|take> <player> <amount>"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(TextUtil.parse(prefix + " &#FF5555Player &#FFFFFF" + args[1] + " &#FF5555not found."));
            return true;
        }

        long amount;
        try {
            amount = Long.parseLong(args[2]);
        } catch (NumberFormatException e) {
            sender.sendMessage(TextUtil.parse(prefix + " &#FF5555Invalid amount: &#FFFFFF" + args[2]));
            return true;
        }

        ShardBalanceService svc = plugin.getShardBalanceService();
        if (svc == null) {
            sender.sendMessage(TextUtil.parse(prefix + " &#FF5555Shard service is not available."));
            return true;
        }

        switch (sub) {
            case "set" -> {
                long newBal = svc.setBalance(target.getUniqueId(), amount);
                String formatted = svc.format(newBal);
                sender.sendMessage(TextUtil.parse(prefix + " &#55FF55Set &#FFFFFF" + target.getName()
                        + "&#55FF55's shards to &#b347ff" + formatted + "&#55FF55."));
                target.sendMessage(TextUtil.parse(prefix + " &#55FF55Your shards have been set to &#b347ff" + formatted + "&#55FF55."));
            }
            case "give" -> {
                long newBal = svc.addShards(target.getUniqueId(), amount);
                String given = svc.format(amount);
                String formatted = svc.format(newBal);
                sender.sendMessage(TextUtil.parse(prefix + " &#55FF55Gave &#b347ff" + given
                        + " &#55FF55shards to &#FFFFFF" + target.getName()
                        + " &#888888(now &#b347ff" + formatted + "&#888888)."));
                target.sendMessage(TextUtil.parse(prefix + " &#55FF55You received &#b347ff" + given
                        + " &#55FF55shards. Balance: &#b347ff" + formatted + "&#55FF55."));
            }
            case "take" -> {
                boolean ok = svc.removeShards(target.getUniqueId(), amount);
                if (!ok) {
                    sender.sendMessage(TextUtil.parse(prefix + " &#FF5555" + target.getName()
                            + " does not have enough shards."));
                } else {
                    long newBal = svc.getBalance(target.getUniqueId());
                    String taken = svc.format(amount);
                    String formatted = svc.format(newBal);
                    sender.sendMessage(TextUtil.parse(prefix + " &#55FF55Took &#b347ff" + taken
                            + " &#55FF55shards from &#FFFFFF" + target.getName()
                            + " &#888888(now &#b347ff" + formatted + "&#888888)."));
                    target.sendMessage(TextUtil.parse(prefix + " &#FF5555" + taken
                            + " shards were taken. Balance: &#b347ff" + formatted + "&#FF5555."));
                }
            }
            default -> sender.sendMessage(TextUtil.parse(prefix
                    + " &#AAAAAAUsage: &#b347ff/shard &#FFFFFF<set|give|take|check> <player> [amount]"));
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("set", "give", "take", "check");
        }
        if (args.length == 2) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .toList();
        }
        return List.of();
    }
}
