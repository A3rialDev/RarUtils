package net.rarsmp.rarutils.rtpqueue.command;



import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtpqueue.RtpQueueService;
import net.rarsmp.rarutils.util.MessageUtil;

import net.rarsmp.rarutils.util.TabCompleteUtil;

import org.bukkit.command.Command;

import org.bukkit.command.CommandExecutor;

import org.bukkit.command.CommandSender;

import org.bukkit.command.TabCompleter;

import org.bukkit.entity.Player;

import org.jetbrains.annotations.NotNull;

import org.jetbrains.annotations.Nullable;



import java.util.List;



public final class RtpQueueCommand implements CommandExecutor, TabCompleter {



    private final RarUtils plugin;



    public RtpQueueCommand(RarUtils plugin) {

        this.plugin = plugin;

    }



    @Override

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,

                             @NotNull String label, @NotNull String[] args) {

        if (!(sender instanceof Player player)) {

            MessageUtil.sendFeature(sender, plugin.getRtpQueueConfig(), "player-only");

            return true;

        }

        RtpQueueService service = plugin.getRtpQueueService();

        if (service == null || plugin.getRtpQueueGuiService() == null) {

            return true;

        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("leave")) {

            service.leaveQueue(player);

            return true;

        }

        plugin.getRtpQueueGuiService().open(player);

        return true;

    }



    @Override

    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,

                                                @NotNull String alias, @NotNull String[] args) {

        if (args.length == 1) {

            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "leave");

        }

        return TabCompleteUtil.none();

    }

}


