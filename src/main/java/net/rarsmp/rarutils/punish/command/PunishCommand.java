package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.*;
import net.rarsmp.rarutils.punish.BanScreen;
import net.rarsmp.rarutils.util.ChatUtils;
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
        long   expiresAt     = preset.resolveExpiresAt(durationArg);

        if (type == PunishType.KICK) {
            Player online = Bukkit.getPlayer(targetUuid);
            if (online == null) {
                sender.sendMessage(ChatUtils.colorize(prefix() + "&cPlayer must be online to kick."));
                return true;
            }
            plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.KICK, reason,
                    getSenderUuid(sender), sender.getName(), -1);
            online.kick(TextUtil.parse(prefix() + "&cYou were kicked.\n&7Reason: &f" + reason));
            broadcast(sender, type, resolvedName, "N/A", reason, null);
            return true;
        }

        if (type == PunishType.WARN) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.WARN, reason,
                    getSenderUuid(sender), sender.getName(), -1);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null) {
                online.sendMessage(ChatUtils.colorize(prefix() + "&eYou have been warned: &f" + reason));
                online.sendActionBar(ChatUtils.colorizeActionBar("&eWarned &8| &7" + reason));
            }
            broadcast(sender, type, resolvedName, "N/A", reason, p.getId());
            return true;
        }

        if (type == PunishType.BLACKLIST) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.BLACKLIST, reason,
                    getSenderUuid(sender), sender.getName(), -1);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null)
                online.kick(BanScreen.build(p, plugin));
            broadcast(sender, type, resolvedName, "perm", reason, p.getId());
            return true;
        }

        if (type == PunishType.BAN) {
            Punishment p = plugin.getPunishmentManager().issue(targetUuid, resolvedName, PunishType.BAN, reason,
                    getSenderUuid(sender), sender.getName(), expiresAt);
            Player online = Bukkit.getPlayer(targetUuid);
            if (online != null)
                online.kick(BanScreen.build(p, plugin));
            String durStr = durationArg != null ? durationArg : preset.getDefaultDuration();
            broadcast(sender, type, resolvedName, durStr, reason, p.getId());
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
                online.sendActionBar(ChatUtils.colorizeActionBar("&cMuted &8| &7" + reason));
            }
            String durStr = durationArg != null ? durationArg : preset.getDefaultDuration();
            broadcast(sender, type, resolvedName, durStr, reason, p.getId());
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
        sender.sendMessage(ChatUtils.colorize(prefix() + "&fHistory for &6" + name + " &8(" + history.size() + " records)"));
        for (Punishment p : history) {
            String status = p.isActive() && !p.isExpired() ? "§aActive" : "§8Expired";
            sender.sendMessage(ChatUtils.colorize(
                    "§8  ▸ §b" + p.getId() + " §8| " + p.getType().label() +
                    " §8| §7" + p.getReason() + " §8| " + status +
                    " §8| §7by §f" + p.getStaffName() + " §8| §7" + p.getFormattedIssuedAt()));
        }
    }

    private void broadcast(CommandSender sender, PunishType type, String target,
                           String duration, String reason, String id) {
        String idPart  = id != null ? " &8[§b" + id + "§8]" : "";
        String durPart = duration.equals("N/A") ? "" : "for &f" + duration + " ";
        String msg = prefix() + type.getColor() + target + " &7has been "
                + type.getVerb() + " " + durPart
                + "&7by &f" + sender.getName() + "&7. Reason: &f" + reason + idPart;
        Bukkit.getOnlinePlayers().stream()
                .filter(p -> p.hasPermission("rarutils.punish.use"))
                .forEach(p -> p.sendMessage(ChatUtils.colorize(msg)));
        sender.sendMessage(ChatUtils.colorize(msg));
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
        if (!sender.hasPermission("rarutils.punish.use")) return List.of();
        if (args.length == 1) {
            List<String> opts = new ArrayList<>(List.of("list", "history"));
            Bukkit.getOnlinePlayers().forEach(p -> opts.add(p.getName()));
            return filter(opts, args[0]);
        }
        if (args.length == 2) {
            return filter(plugin.getPunishPresetManager().getNames(), args[1]);
        }
        if (args.length == 3) {

            PunishPreset preset = plugin.getPunishPresetManager().get(args[1]);
            if (preset != null && (preset.getType() == PunishType.BAN || preset.getType() == PunishType.MUTE)
                    && preset.getType() != PunishType.BLACKLIST) {
                return filter(List.of("1h", "6h", "1d", "7d", "30d", "perm"), args[2]);
            }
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
