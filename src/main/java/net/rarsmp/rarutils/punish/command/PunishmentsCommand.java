package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.*;
import net.rarsmp.rarutils.util.ChatUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class PunishmentsCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public PunishmentsCommand(RarUtils plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("rarutils.punish.use")) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        String cmdName = String.valueOf(cmd.getName()).toLowerCase(Locale.ROOT);
        if (cmdName.equals("unbanwave")) {
            if (args.length >= 1) {
                return handleSingleUnpunish(sender, args[0], PunishType.BAN);
            }
            return handleWaveCommand(sender, WaveConfirmHolder.WaveType.UNBAN);
        }
        if (cmdName.equals("unmutewave")) {
            if (args.length >= 1) {
                return handleSingleUnpunish(sender, args[0], PunishType.MUTE);
            }
            return handleWaveCommand(sender, WaveConfirmHolder.WaveType.UNMUTE);
        }
        if (args.length == 0) {
            sendUsage(sender, label);
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "unbanwave" -> {
                return handleWaveCommand(sender, WaveConfirmHolder.WaveType.UNBAN);
            }

            case "unmutewave" -> {
                return handleWaveCommand(sender, WaveConfirmHolder.WaveType.UNMUTE);
            }

            case "reload" -> {
                if (!sender.hasPermission("rarutils.punish.admin")) {
                    sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
                    return true;
                }
                plugin.getPunishMessageService().reload();
                sender.sendMessage(ChatUtils.colorize(
                        plugin.getPunishMessageService().get("prefix")
                                + "&aPunishment messages reloaded."));
            }

            default -> sendUsage(sender, label);
        }
        return true;
    }

    private boolean handleWaveCommand(CommandSender sender, WaveConfirmHolder.WaveType waveType) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("player-only"));
            return true;
        }
        if (!player.hasPermission("rarutils.punish.admin")) {
            player.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        WaveConfirmGUI.open(player, plugin, waveType);
        return true;
    }

    private boolean handleSingleUnpunish(CommandSender sender, String playerName, PunishType type) {
        if (!sender.hasPermission("rarutils.punish.admin")) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
        String resolvedName = target.getName() != null ? target.getName() : playerName;
        Punishment active = null;
        Punishment byIdentifier = plugin.getPunishmentManager().findByIdentifier(playerName);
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
            active = plugin.getPunishmentManager().getActivePunishmentByName(resolvedName, type);
        }
        if (active == null) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    type == PunishType.BAN ? "check.ban-not" : "check.mute-not",
                    "player", resolvedName));
            return true;
        }
        plugin.getPunishmentManager().revoke(active.getId(), sender.getName());
        plugin.getPunishMessageService().broadcast(
                type == PunishType.BAN ? "broadcasts.unban" : "broadcasts.unmute",
                "player", resolvedName,
                "staff", sender.getName());
        return true;
    }

    private void sendUsage(CommandSender sender, String label) {
        sender.sendMessage(ChatUtils.colorize(
                "&7Usage: /" + label + " &8<&funbanwave &8| &funmutewave &8| &freload&8>"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        String cmdName = String.valueOf(cmd.getName()).toLowerCase(Locale.ROOT);
        if (cmdName.equals("unbanwave") || cmdName.equals("unmutewave")) {
            if (args.length == 1) {
                String lower = args[0].toLowerCase(Locale.ROOT);
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(lower))
                        .toList();
            }
            return List.of();
        }
        if (args.length == 1) {
            String lower = args[0].toLowerCase();
            return Arrays.asList("unbanwave", "unmutewave", "reload")
                    .stream()
                    .filter(s -> s.startsWith(lower))
                    .toList();
        }
        return List.of();
    }
}
