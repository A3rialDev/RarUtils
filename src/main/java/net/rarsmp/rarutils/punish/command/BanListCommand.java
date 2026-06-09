package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.BanListGUI;
import net.rarsmp.rarutils.punish.BanListHolder;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class BanListCommand implements CommandExecutor {

    private final RarUtils plugin;

    public BanListCommand(RarUtils plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("player-only"));
            return true;
        }
        if (!player.hasPermission("rarutils.punish.list")) {
            player.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        plugin.getPunishMessageService().playSound(player, "gui-open");
        BanListGUI.open(player, plugin, new BanListHolder());
        return true;
    }
}
