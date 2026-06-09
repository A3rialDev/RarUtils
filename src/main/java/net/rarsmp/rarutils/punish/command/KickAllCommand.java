package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ChatUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class KickAllCommand implements CommandExecutor {

    private final RarUtils plugin;

    public KickAllCommand(RarUtils plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("rarutils.punish.kick")) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }

        String reason    = args.length > 0 ? String.join(" ", args) : "No reason provided.";
        String staffName = sender.getName();

        Component screen = plugin.getPunishMessageService().getScreenComponent(
                "kickall-screen.lines",
                "reason", reason,
                "staff",  staffName);

        // Collect into a snapshot to avoid ConcurrentModificationException
        List<Player> targets = new ArrayList<>(Bukkit.getOnlinePlayers());
        int count = 0;
        for (Player target : targets) {
            if (target.hasPermission("rarutils.punish.use")) continue; // keep staff online
            target.kick(screen);
            count++;
        }

        plugin.getPunishMessageService().broadcast(
                "broadcasts.kickall", "staff", staffName, "reason", reason);
        plugin.getPunishMessageService().playSoundToStaff("kick");

        if (sender instanceof Player p) {
            p.sendMessage(ChatUtils.colorize("&7Kicked &f" + count + " &7player(s)."));
        }
        return true;
    }
}
