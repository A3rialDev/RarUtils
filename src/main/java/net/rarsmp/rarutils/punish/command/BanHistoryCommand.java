package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.BanHistoryGUI;
import net.rarsmp.rarutils.punish.BanHistoryHolder;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.util.ChatUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles both /banhistory and /mutehistory.
 * The {@code type} constructor argument determines which history is shown.
 */
public class BanHistoryCommand implements CommandExecutor, TabCompleter {

    private final RarUtils   plugin;
    private final PunishType type;

    public BanHistoryCommand(RarUtils plugin, PunishType type) {
        this.plugin = plugin;
        this.type   = type;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("player-only"));
            return true;
        }
        if (!player.hasPermission("rarutils.punish.history")) {
            player.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(ChatUtils.colorize("&7Usage: /" + label + " <player>"));
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        String name = target.getName() != null ? target.getName() : args[0];

        plugin.getPunishMessageService().playSound(player, "gui-open");
        BanHistoryGUI.open(player, plugin, new BanHistoryHolder(target.getUniqueId(), name, type));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length != 1) return List.of();
        String lower = args[0].toLowerCase();
        List<String> out = new ArrayList<>();
        Bukkit.getOnlinePlayers().forEach(p -> {
            if (p.getName().toLowerCase().startsWith(lower)) out.add(p.getName());
        });
        return out;
    }
}
