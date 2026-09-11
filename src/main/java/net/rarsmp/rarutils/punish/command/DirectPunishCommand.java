package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.AnticheatPunishHelper;
import net.rarsmp.rarutils.punish.BanScreen;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.util.ChatUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

public class DirectPunishCommand implements CommandExecutor, TabCompleter {

    private final RarUtils   plugin;
    private final PunishType type;

    public DirectPunishCommand(RarUtils plugin, PunishType type) {
        this.plugin = plugin;
        this.type   = type;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {

        if (!sender.hasPermission("rarutils.punish." + type.name().toLowerCase())) {
            sender.sendMessage(ChatUtils.permissionDenied());
            return true;
        }

        int minArgs = type == PunishType.BLACKLIST ? 1 : 2;
        if (args.length < minArgs) {
            boolean hasDuration = type == PunishType.BAN || type == PunishType.MUTE;
            sender.sendMessage(ChatUtils.colorize(
                    plugin.getPunishMessageService().get("prefix")
                            + "&cUsage: /" + label + " <player> <reason>"
                            + (hasDuration ? " [duration]" : "")));
            return true;
        }

        String targetName = args[0];
        String durationStr = "perm";
        String reason;
        boolean explicitDuration = false;

        if (type == PunishType.BAN || type == PunishType.MUTE) {
            String lastArg = args[args.length - 1];
            if (isDuration(lastArg)) {
                explicitDuration = true;
                durationStr = lastArg;
                reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1));
            } else {
                reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            }
        } else if (type == PunishType.BLACKLIST) {
            reason = args.length >= 2
                    ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                    : "Blacklisted";
        } else {
            reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        }

        if (reason.isBlank()) {
            sender.sendMessage(ChatUtils.colorize(
                    plugin.getPunishMessageService().get("prefix") + "&cPlease provide a reason."));
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
        if (!target.hasPlayedBefore() && Bukkit.getPlayer(targetName) == null) {
            sender.sendMessage(plugin.getPunishMessageService()
                    .getComponent("player-not-found", "player", targetName));
            return true;
        }

        UUID   targetUuid    = target.getUniqueId();
        String resolvedName  = target.getName() != null ? target.getName() : targetName;

        // Bypass check — online check only; offline players can't have perms loaded
        Player onlineTarget = Bukkit.getPlayer(targetUuid);
        if (onlineTarget != null && plugin.isPunishBypass(onlineTarget)) {
            sender.sendMessage(plugin.getPunishMessageService()
                    .getComponent("bypass", "player", resolvedName));
            return true;
        }

        long   expiresAt     = -1;
        if (type == PunishType.BAN || type == PunishType.MUTE) {
            if (explicitDuration) {
                expiresAt = Punishment.parseDuration(durationStr);
            } else if (plugin.getPunishmentEscalationService() != null) {
                expiresAt = plugin.getPunishmentEscalationService().resolveExpiresAt(
                        targetUuid, type, Punishment.parseDuration(durationStr), null);
            } else {
                expiresAt = Punishment.parseDuration(durationStr);
            }
        }

        UUID senderUuid = sender instanceof Player p
                ? p.getUniqueId()
                : UUID.fromString("00000000-0000-0000-0000-000000000000");

        Punishment punishment = plugin.getPunishmentManager()
                .issue(targetUuid, resolvedName, type, reason, senderUuid, sender.getName(), expiresAt);

        // Duration display label
        String durLabel = buildDurationLabel(durationStr, expiresAt);

        switch (type) {

            case KICK -> {
                Player online = Bukkit.getPlayer(targetUuid);
                if (online == null) {
                    sender.sendMessage(ChatUtils.colorize(
                            plugin.getPunishMessageService().get("prefix")
                                    + "&cPlayer must be online to kick."));
                    return true;
                }
                online.kick(plugin.getPunishMessageService().getScreenComponent(
                        "kick-screen.lines",
                        "reason", reason,
                        "staff",  sender.getName()));
                plugin.getPunishMessageService().broadcastToStaff(
                        "broadcasts.kick",
                        "player", resolvedName, "staff", sender.getName(),
                        "reason", reason,       "id",    punishment.getId());
            }

            case WARN -> {
                if (AnticheatPunishHelper.isAnticheatInvocation(sender, reason)) {
                    issueAnticheatBan(sender, targetUuid, resolvedName, reason);
                    return true;
                }
                Player online = Bukkit.getPlayer(targetUuid);
                if (online != null) {
                    online.sendMessage(plugin.getPunishMessageService().getComponent(
                            "broadcasts.warn-player", "reason", reason));
                    online.sendActionBar(ChatUtils.colorize("&eWarned &8| &7" + reason));
                }
                plugin.getPunishMessageService().broadcastToStaff(
                        "broadcasts.warn",
                        "player", resolvedName, "staff", sender.getName(),
                        "reason", reason,       "id",    punishment.getId());
                applyWarnEscalation(targetUuid, resolvedName, senderUuid, sender.getName());
            }

            case BAN -> {
                Player online = Bukkit.getPlayer(targetUuid);
                if (online != null) {
                    online.kick(BanScreen.build(punishment, plugin));
                }
                plugin.getPunishMessageService().broadcastToAll(
                        "broadcasts.ban",
                        "player", resolvedName, "duration", durLabel,
                        "staff",  sender.getName(),
                        "reason", reason,       "id",       punishment.getId());
            }

            case MUTE -> {
                Player online = Bukkit.getPlayer(targetUuid);
                if (online != null) {
                    String playerDuration = punishment.isPermanent()
                            ? plugin.getPunishMessageService().get("duration.permanent")
                            : Punishment.formatDuration(Math.max(0, punishment.getExpiresAt() - System.currentTimeMillis()));
                    online.sendMessage(plugin.getPunishMessageService().getComponent(
                            "mute-issued-player",
                            "reason", reason,
                            "duration", playerDuration,
                            "id", punishment.getId()
                    ));
                }
                plugin.getPunishMessageService().broadcastToStaff(
                        "broadcasts.mute",
                        "player", resolvedName, "duration", durLabel,
                        "staff",  sender.getName(),
                        "reason", reason,       "id",       punishment.getId());
            }

            case BLACKLIST -> {
                Player online = Bukkit.getPlayer(targetUuid);
                if (online != null) {
                    online.kick(BanScreen.build(punishment, plugin));
                }
                plugin.getPunishMessageService().broadcastToAll(
                        "broadcasts.ban",
                        "player", resolvedName, "duration", plugin.getPunishMessageService().get("duration.permanent"),
                        "staff", sender.getName(),
                        "reason", reason, "id", punishment.getId());
            }

            default -> { /* handled above */ }
        }

        return true;
    }

    // ---- Helpers ----

    private String buildDurationLabel(String durationStr, long expiresAt) {
        if (expiresAt == -1) return plugin.getPunishMessageService().get("duration.perm-label");
        return "for &f" + Punishment.formatDuration(
                expiresAt - System.currentTimeMillis());
    }

    private static boolean isDuration(String s) {
        String lower = s.toLowerCase();
        if (lower.equals("perm") || lower.equals("permanent") || lower.equals("-1")) return true;
        return Pattern.compile("^(\\d+[smhdwy])+$").matcher(lower).matches();
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.punish." + type.name().toLowerCase())) {
            return List.of();
        }
        if (type == PunishType.BAN || type == PunishType.MUTE) {
            return PunishDirectTabCompleter.complete(type, args);
        }
        if (args.length == 1) {
            List<String> opts = new ArrayList<>();
            Bukkit.getOnlinePlayers().forEach(p -> opts.add(p.getName()));
            return filter(opts, args[0]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> list, String prefix) {
        String lower = prefix.toLowerCase();
        List<String> out = new ArrayList<>();
        for (String s : list) if (s.toLowerCase().startsWith(lower)) out.add(s);
        return out;
    }

    private void applyWarnEscalation(UUID targetUuid, String targetName, UUID staffUuid, String staffName) {
        if (!AnticheatPunishHelper.isStaffWarnSource(staffUuid, staffName)) {
            return;
        }
        if (plugin.getWarnEscalationService() == null) {
            return;
        }
        int activeWarns = plugin.getPunishmentManager().countActiveWarns(targetUuid);
        plugin.getWarnEscalationService().applyAfterWarn(targetUuid, targetName, activeWarns, staffUuid, staffName);
    }

    private void issueAnticheatBan(CommandSender sender, UUID targetUuid, String targetName, String reason) {
        String staffName = sender.getName() != null ? sender.getName() : "Anticheat";
        UUID staffUuid = sender instanceof Player player
                ? player.getUniqueId()
                : AnticheatPunishHelper.ANTICHEAT_UUID;
        long expiresAt;
        if (plugin.getPunishmentEscalationService() != null) {
            expiresAt = plugin.getPunishmentEscalationService().resolveExpiresAt(
                    targetUuid, PunishType.BAN, Punishment.parseDuration("12h"), null);
        } else {
            expiresAt = Punishment.parseDuration("12h");
        }
        String banReason = reason.contains("Cheating") || reason.contains("cheating")
                ? reason
                : "Cheating — " + reason;
        Punishment ban = plugin.getPunishmentManager().issue(
                targetUuid, targetName, PunishType.BAN, banReason, staffUuid, "Anticheat", expiresAt, false);
        Player online = Bukkit.getPlayer(targetUuid);
        if (online != null && online.isOnline()) {
            online.kick(BanScreen.build(ban, plugin));
        }
        String durLabel = ban.isPermanent()
                ? "perm"
                : Punishment.formatDuration(Math.max(0, ban.getExpiresAt() - System.currentTimeMillis()));
        plugin.getPunishMessageService().broadcastToStaff(
                "broadcasts.ban",
                "player", targetName,
                "duration", durLabel,
                "staff", "Anticheat",
                "reason", banReason,
                "id", ban.getId());
    }
}
