package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishmentResolver;
import net.rarsmp.rarutils.punish.PunishType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Handles /checkban and /checkmute.
 * Accepts a player name or punishment identifier (#F9239, F9239, P-0001).
 */
public class CheckPunishCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final PunishType type;

    public CheckPunishCommand(RarUtils plugin, PunishType type) {
        this.plugin = plugin;
        this.type = type;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("rarutils.punish.use")) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    type == PunishType.BAN ? "check.ban-usage" : "check.mute-usage"));
            return true;
        }

        if (PunishmentResolver.isIdentifier(args[0])) {
            handleIdentifierCheck(sender, args[0]);
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        String name = target.getName() != null ? target.getName() : args[0];

        Punishment active = type == PunishType.BAN
                ? plugin.getPunishmentManager().getActiveBan(target.getUniqueId())
                : plugin.getPunishmentManager().getActiveMute(target.getUniqueId());

        sendActiveResult(sender, name, active);
        return true;
    }

    private void handleIdentifierCheck(CommandSender sender, String rawId) {
        Punishment punishment = plugin.getPunishmentManager().findByIdentifier(rawId);
        String id = punishment != null
                ? punishment.getId()
                : plugin.getPunishmentManager().normalizeIdentifier(rawId);
        if (id == null) {
            id = rawId;
        }

        if (punishment == null) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    "check.identifier-not-found", "id", id));
            return;
        }
        if (!plugin.getPunishmentManager().matchesCheckType(punishment, type)) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    "check.identifier-wrong-type",
                    "id", punishment.getId(),
                    "type", type == PunishType.BAN ? "ban" : "mute"));
            return;
        }

        if (!punishment.isActive() || punishment.isExpired()) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    type == PunishType.BAN ? "check.ban-not" : "check.mute-not",
                    "player", punishment.getPlayerName()));
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    "check.identifier-inactive",
                    "id", punishment.getId(),
                    "player", punishment.getPlayerName(),
                    "reason", punishment.getReason(),
                    "staff", punishment.getStaffName(),
                    "date", punishment.getFormattedIssuedAt()));
            return;
        }

        sendActiveResult(sender, punishment.getPlayerName(), punishment);
    }

    private void sendActiveResult(CommandSender sender, String playerName, Punishment punishment) {
        boolean isBan = type == PunishType.BAN;
        if (punishment == null) {
            sender.sendMessage(plugin.getPunishMessageService()
                    .getComponent(isBan ? "check.ban-not" : "check.mute-not", "player", playerName));
            return;
        }

        String expires = punishment.isPermanent()
                ? plugin.getPunishMessageService().get("duration.permanent")
                : Punishment.formatDuration(punishment.getRemainingMs());
        sender.sendMessage(plugin.getPunishMessageService().getComponent(
                isBan ? "check.ban-active" : "check.mute-active",
                "player", playerName,
                "reason", punishment.getReason(),
                "staff", punishment.getStaffName(),
                "date", punishment.getFormattedIssuedAt(),
                "expires", expires,
                "id", punishment.getId()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String lower = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (lower.startsWith("#") || lower.startsWith("p-")) {
            for (Punishment punishment : plugin.getPunishmentManager().getAll()) {
                if (!plugin.getPunishmentManager().matchesCheckType(punishment, type)) {
                    continue;
                }
                String id = punishment.getId();
                if (id.toLowerCase(Locale.ROOT).startsWith(lower)) {
                    out.add(id);
                }
            }
            return out;
        }
        Bukkit.getOnlinePlayers().forEach(player -> {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(player.getName());
            }
        });
        return out;
    }
}
