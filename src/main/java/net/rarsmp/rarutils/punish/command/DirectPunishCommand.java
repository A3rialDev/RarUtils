package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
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

        if (type == PunishType.BAN || type == PunishType.MUTE) {
            String lastArg = args[args.length - 1];
            if (isDuration(lastArg)) {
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
            expiresAt = Punishment.parseDuration(durationStr);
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
                plugin.getPunishMessageService().broadcast(
                        "broadcasts.kick",
                        "player", resolvedName, "staff", sender.getName(),
                        "reason", reason,       "id",    punishment.getId());
            }

            case WARN -> {
                Player online = Bukkit.getPlayer(targetUuid);
                if (online != null) {
                    online.sendMessage(plugin.getPunishMessageService().getComponent(
                            "broadcasts.warn-player", "reason", reason));
                    online.sendActionBar(ChatUtils.colorize("&eWarned &8| &7" + reason));
                }
                plugin.getPunishMessageService().broadcast(
                        "broadcasts.warn",
                        "player", resolvedName, "staff", sender.getName(),
                        "reason", reason,       "id",    punishment.getId());
            }

            case BAN -> {
                Player online = Bukkit.getPlayer(targetUuid);
                if (online != null) {
                    online.kick(BanScreen.build(punishment, plugin));
                }
                plugin.getPunishMessageService().broadcast(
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
                plugin.getPunishMessageService().broadcast(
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
                plugin.getPunishMessageService().broadcast(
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
        if (!sender.hasPermission("rarutils.punish." + type.name().toLowerCase())) return List.of();
        if (args.length == 1) {
            List<String> opts = new ArrayList<>();
            Bukkit.getOnlinePlayers().forEach(p -> opts.add(p.getName()));
            return filter(opts, args[0]);
        }
        if (args.length > 2 && (type == PunishType.BAN || type == PunishType.MUTE)) {
            return filter(List.of("1h", "6h", "1d", "7d", "30d", "perm"), args[args.length - 1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> list, String prefix) {
        String lower = prefix.toLowerCase();
        List<String> out = new ArrayList<>();
        for (String s : list) if (s.toLowerCase().startsWith(lower)) out.add(s);
        return out;
    }
}
