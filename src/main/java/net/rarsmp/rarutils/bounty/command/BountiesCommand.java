package net.rarsmp.rarutils.bounty.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class BountiesCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public BountiesCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getBountiesConfig(), "player-only");
            return true;
        }
        if (plugin.getBountyGuiService() == null) {
            return true;
        }
        plugin.getBountyGuiService().open(player, 0, "");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args) {
        if (args.length == 1) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "list", "gui");
        }
        return Collections.emptyList();
    }
}
