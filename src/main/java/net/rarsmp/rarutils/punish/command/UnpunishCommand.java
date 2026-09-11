package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.Punishment;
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

public class UnpunishCommand implements CommandExecutor, TabCompleter {

    private final RarUtils   plugin;
    private final PunishType type;

    public UnpunishCommand(RarUtils plugin, PunishType type) {
        this.plugin = plugin;
        this.type   = type;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("rarutils.punish." + type.name().toLowerCase())) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(ChatUtils.colorize("&7Usage: /" + label + " <player>"));
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        String name = target.getName() != null ? target.getName() : args[0];

        Punishment active = null;
        Punishment byIdentifier = plugin.getPunishmentManager().findByIdentifier(args[0]);
        if (byIdentifier != null && byIdentifier.isActive() && !byIdentifier.isExpired()
                && plugin.getPunishmentManager().matchesCheckType(byIdentifier, type)) {
            active = byIdentifier;
        }
        if (active == null) {
            active = type == PunishType.BAN
                    ? plugin.getPunishmentManager().getActiveBan(target.getUniqueId())
                    : plugin.getPunishmentManager().getActivePunishment(target.getUniqueId(), type);
        }
        if (active == null) {
            active = plugin.getPunishmentManager().getActivePunishmentByName(name, type);
        }
        if (active == null) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    type == PunishType.BAN ? "check.ban-not" : "check.mute-not",
                    "player", name));
            return true;
        }

        plugin.getPunishmentManager().revoke(active.getId(), sender.getName());

        // Broadcast to staff
        String broadcastKey = type == PunishType.BAN ? "broadcasts.unban" : "broadcasts.unmute";
        plugin.getPunishMessageService().broadcast(broadcastKey,
                "player", name, "staff", sender.getName());

        // Notify the target player if online
        Player online = Bukkit.getPlayer(target.getUniqueId());
        if (online != null) {
            if (type == PunishType.MUTE) {
                online.sendMessage(ChatUtils.colorize(
                        plugin.getPunishMessageService().get("prefix") + "&aYou have been unmuted."));
            }
            plugin.getPunishMessageService().playSound(online,
                    type == PunishType.BAN ? "unban" : "unmute");
        }

        // Play sound to all staff
        plugin.getPunishMessageService().playSoundToStaff(
                type == PunishType.BAN ? "unban" : "unmute");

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
