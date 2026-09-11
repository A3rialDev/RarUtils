package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishmentResolver;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CheckIdentifierCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public CheckIdentifierCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("rarutils.punish.use")) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(plugin.getPunishMessageService().getComponent("checkidentifier.usage"));
            return true;
        }

        Punishment punishment = plugin.getPunishmentManager().findByIdentifier(args[0]);
        if (punishment == null) {
            String id = plugin.getPunishmentManager().normalizeIdentifier(args[0]);
            if (id == null) {
                id = args[0];
            }
            sender.sendMessage(plugin.getPunishMessageService().getComponent(
                    "check.identifier-not-found", "id", id));
            return true;
        }

        String expires = punishment.isPermanent()
                ? plugin.getPunishMessageService().get("duration.permanent")
                : punishment.isActive() && !punishment.isExpired()
                ? Punishment.formatDuration(punishment.getRemainingMs())
                : plugin.getPunishMessageService().get("duration.expired");

        String status = !punishment.isActive() || punishment.isExpired()
                ? plugin.getPunishMessageService().get("checkidentifier.status-inactive")
                : plugin.getPunishMessageService().get("checkidentifier.status-active");

        sender.sendMessage(plugin.getPunishMessageService().getScreenComponent(
                "checkidentifier.detail-lines",
                "id", punishment.getId(),
                "player", punishment.getPlayerName(),
                "type", punishment.getType().label(),
                "reason", punishment.getReason(),
                "staff", punishment.getStaffName(),
                "date", punishment.getFormattedIssuedAt(),
                "expires", expires,
                "status", status));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !sender.hasPermission("rarutils.punish.use")) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Punishment punishment : plugin.getPunishmentManager().getAll()) {
            String id = punishment.getId();
            if (id.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(id);
            }
        }
        return out;
    }
}
