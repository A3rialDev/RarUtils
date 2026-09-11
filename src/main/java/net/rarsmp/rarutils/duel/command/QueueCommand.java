package net.rarsmp.rarutils.duel.command;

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
import java.util.Locale;

public final class QueueCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public QueueCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "player-only");
            return true;
        }
        if (args.length >= 1) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("leave")) {
                plugin.getDuelService().leaveQueue(player);
                return true;
            }
            if (sub.equals("join")) {
                plugin.getDuelService().joinQueue(player);
                return true;
            }
        }
        if (plugin.getDuelService().isQueued(player.getUniqueId())) {
            plugin.getDuelService().leaveQueue(player);
        } else {
            plugin.getDuelGuiService().openQueue(player);
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "join", "leave");
        }
        return Collections.emptyList();
    }
}
