package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.*;
import net.rarsmp.rarutils.punish.AnticheatPunishHelper;
import net.rarsmp.rarutils.util.ChatUtils;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PunishCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public PunishCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    private String prefix() {
        return plugin.getPunishMessageService().get("prefix");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("rarutils.punish.use")) {
            sender.sendMessage(ChatUtils.permissionDenied());
            return true;
        }

        if (args.length == 0 || (args.length == 1 && args[0].equalsIgnoreCase("list"))) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(ChatUtils.colorize(prefix() + "&cOnly players can open the GUI."));
                return true;
            }
            PunishListGUI.open(player, plugin, new PunishListHolder());
            return true;
        }

        if (args[0].equalsIgnoreCase("history") && args.length >= 2) {
            handleHistory(sender, args[1]);
            return true;
        }

        if (args.length < 2) { sendHelp(sender); return true; }

        String targetName  = args[0];
        String presetName  = args[1];
        String durationArg = args.length >= 3 ? args[2] : null;

        PunishPreset preset = plugin.getPunishPresetManager().get(presetName);
        if (preset == null) {
            sender.sendMessage(ChatUtils.colorize(prefix() + "&cUnknown reason &f" + presetName
                    + "&c. Available: &f" + String.join("&c, &f", plugin.getPunishPresetManager().getNames())));
            return true;
        }

        PunishType type = preset.getType();

        if (!sender.hasPermission("rarutils.punish." + type.name().toLowerCase())) {
            sender.sendMessage(ChatUtils.permissionDenied());
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
        if (!target.hasPlayedBefore() && Bukkit.getPlayer(targetName) == null) {
            sender.sendMessage(ChatUtils.colorize(prefix() + "&cPlayer &f" + targetName + " &cnot found."));
            return true;
        }
        UUID   targetUuid    = target.getUniqueId();
        String resolvedName  = target.getName() != null ? target.getName() : targetName;

        // Bypass check — online check only; offline players can't have perms loaded
        Player onlineTarget = Bukkit.getPlayer(targetUuid);
        if (onlineTarget != null && plugin.isPunishBypass(onlineTarget)) {
            sender.sendMessage(ChatUtils.colorize(prefix() + "&c" + resolvedName + " &7is immune to punishments."));
            return true;
        }
        String reason        = preset.getName();
        long   expiresAt     = plugin.getPunishmentEscalationService().resolveExpiresAt(
                targetUuid, type, preset.resolveExpiresAt(null), durationArg);

        if (type == PunishType.KICK) {
            Player online = Bukkit.getPlayer(targetUuid);
            if (online == null) {
                sender.sendMessage(ChatUtils.colorize(prefix() + "&cPlayer must be online to kick."));
                return true;
            }
            plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.KICK, reason,
                    getSenderUuid(sender), sender.getName(), -1);
            online.kick(TextUtil.parse(prefix() + "&cYou were kicked.\n&7Reason: &f" + reason));
            broadcastStaff(sender, type, resolvedName, "N/A", reason, null);
            return true;
        }

        if (type == PunishType.WARN) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.WARN, reason,
                    getSenderUuid(sender), sender.getName(), -1);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null) {
                online.sendMessage(ChatUtils.colorize(prefix() + "&eYou have been warned: &f" + reason));
                online.sendActionBar(ChatUtils.colorizeActionBar("&eWarned &7| &f" + reason));
            }
            broadcastStaff(sender, type, resolvedName, "N/A", reason, p.getId());
            applyWarnEscalation(targetUuid, resolvedName, getSenderUuid(sender), sender.getName());
            return true;
        }

        if (type == PunishType.BLACKLIST) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.BLACKLIST, reason,
                    getSenderUuid(sender), sender.getName(), -1);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null)
                online.kick(BanScreen.build(p, plugin));
            broadcastAll(sender, type, resolvedName, "perm", reason, p.getId());
            return true;
        }

        if (type == PunishType.BAN) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.BAN, reason,
                    getSenderUuid(sender), sender.getName(), expiresAt);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null)
                online.kick(BanScreen.build(p, plugin));
            String durStr = durationArg != null ? durationArg : preset.getDefaultDuration();
            broadcastAll(sender, type, resolvedName, durStr, reason, p.getId());
            return true;
        }

        if (type == PunishType.MUTE) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.MUTE, reason,
                    getSenderUuid(sender), sender.getName(), expiresAt);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null) {
                String playerDuration = p.isPermanent()
                        ? plugin.getPunishMessageService().get("duration.permanent")
                        : Punishment.formatDuration(Math.max(0, p.getExpiresAt() - System.currentTimeMillis()));
                online.sendMessage(plugin.getPunishMessageService().getComponent(
                        "mute-issued-player",
                        "reason", reason,
                        "duration", playerDuration,
                        "id", p.getId()
                ));
                online.sendActionBar(ChatUtils.colorizeActionBar("&cMuted &7| &f" + reason));
            }
            String durStr = durationArg != null ? durationArg : preset.getDefaultDuration();
            broadcastStaff(sender, type, resolvedName, durStr, reason, p.getId());
            return true;
        }

        return true;
    }

    private void handleHistory(CommandSender sender, String name) {
        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(name);
        List<Punishment> history = plugin.getPunishmentManager().getForPlayer(target.getUniqueId());
        if (history.isEmpty()) {
            sender.sendMessage(ChatUtils.colorize(prefix() + "&7No punishments found for &f" + name + "&7."));
            return;
        }
            sender.sendMessage(ChatUtils.colorize(prefix() + "&fHistory for &6" + name + " &7(" + history.size() + " records)"));
        for (Punishment p : history) {
            String status = p.isActive() && !p.isExpired() ? "§aActive" : "§7Expired";
            sender.sendMessage(ChatUtils.colorize(
                    "§7  ▸ &#F29348" + p.getId() + " §7| " + p.getType().label() +
                    " §7| &f" + p.getReason() + " §7| " + status +
                    " §7| &fby &f" + p.getStaffName() + " §7| &f" + p.getFormattedIssuedAt()));
        }
    }

    private void broadcastStaff(CommandSender sender, PunishType type, String target,
                                String duration, String reason, String id) {
        String key = switch (type) {
            case MUTE -> "broadcasts.mute";
            case KICK -> "broadcasts.kick";
            case WARN -> "broadcasts.warn";
            default -> null;
        };
        if (key == null) {
            return;
        }
        plugin.getPunishMessageService().broadcastToStaff(key,
                "player", target,
                "duration", formatBroadcastDuration(duration),
                "staff", sender.getName(),
                "reason", reason,
                "id", id != null ? id : "");
    }

    private void broadcastAll(CommandSender sender, PunishType type, String target,
                              String duration, String reason, String id) {
        plugin.getPunishMessageService().broadcastToAll("broadcasts.ban",
                "player", target,
                "duration", formatBroadcastDuration(duration),
                "staff", sender.getName(),
                "reason", reason,
                "id", id != null ? id : "");
    }

    private static String formatBroadcastDuration(String duration) {
        if (duration == null || duration.isBlank() || duration.equals("N/A")) {
            return "";
        }
        if (duration.equals("perm")) {
            return "permanently";
        }
        return "for " + duration;
    }

    private void sendHelp(CommandSender s) {
        List<String> names = plugin.getPunishPresetManager().getNames();
        s.sendMessage(ChatUtils.colorize(prefix() + "&7Usage:"));
        s.sendMessage(ChatUtils.colorize("§8▸ §7/punish &f<player> <reason> &8[&7duration&8]"));
        s.sendMessage(ChatUtils.colorize("§8▸ §7/punish &flist"));
        s.sendMessage(ChatUtils.colorize("§8▸ §7/punish &fhistory <player>"));
        s.sendMessage(ChatUtils.colorize("§7Reasons: &f" + String.join("&7, &f", names)));
        s.sendMessage(ChatUtils.colorize("§7Duration examples: §f1d &7= 1 day, §f2h30m &7= 2.5 hours, §fperm &7= permanent"));
    }

    private static UUID getSenderUuid(CommandSender sender) {
        return sender instanceof Player p ? p.getUniqueId()
                : UUID.fromString("00000000-0000-0000-0000-000000000000");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission("rarutils.punish.use")) {
            return TabCompleteUtil.none();
        }
        if (args.length == 1) {
            return TabCompleteUtil.merge(
                    TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "list", "history"),
                    TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 0), plugin));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("history")) {
            return TabCompleteUtil.onlinePlayers(TabCompleteUtil.arg(args, 1), plugin);
        }
        if (args.length == 2) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 1), plugin.getPunishPresetManager().getNames());
        }
        if (args.length == 3) {
            PunishPreset preset = plugin.getPunishPresetManager().get(args[1]);
            if (preset != null && (preset.getType() == PunishType.BAN || preset.getType() == PunishType.MUTE)
                    && preset.getType() != PunishType.BLACKLIST) {
                return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 2),
                        "1h", "6h", "1d", "7d", "30d", "perm");
            }
        }
        return TabCompleteUtil.none();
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
}
