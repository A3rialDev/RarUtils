package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.BanHistoryGUI;
import net.rarsmp.rarutils.punish.BanHistoryHolder;
import net.rarsmp.rarutils.punish.PunishDetailGUI;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishmentResolver;
import net.rarsmp.rarutils.punish.PunishType;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Handles /banhistory, /mutehistory, and /warnhistory.
 * Accepts a player name or punishment identifier.
 */
public class BanHistoryCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;
    private final PunishType type;

    public BanHistoryCommand(RarUtils plugin, PunishType type) {
        this.plugin = plugin;
        this.type = type;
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
            player.sendMessage(plugin.getPunishMessageService().getComponent(usageKey()));
            return true;
        }

        if (PunishmentResolver.isIdentifier(args[0])) {
            Punishment punishment = plugin.getPunishmentManager().findByIdentifier(args[0]);
            if (punishment == null) {
                String id = plugin.getPunishmentManager().normalizeIdentifier(args[0]);
                player.sendMessage(plugin.getPunishMessageService().getComponent(
                        "check.identifier-not-found", "id", id != null ? id : args[0]));
                return true;
            }
            if (punishment.getType() != type) {
                player.sendMessage(plugin.getPunishMessageService().getComponent(
                        "check.identifier-wrong-type",
                        "id", punishment.getId(),
                        "type", typeLabel()));
                return true;
            }
            PunishDetailGUI.openLookup(player, punishment, plugin);
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        String name = target.getName() != null ? target.getName() : args[0];

        BanHistoryGUI.open(player, plugin, new BanHistoryHolder(target.getUniqueId(), name, type));
        return true;
    }

    private String usageKey() {
        return switch (type) {
            case BAN -> "check.banhistory-usage";
            case MUTE -> "check.mutehistory-usage";
            case WARN -> "check.warnhistory-usage";
            default -> "check.banhistory-usage";
        };
    }

    private String typeLabel() {
        return switch (type) {
            case BAN -> "ban";
            case MUTE -> "mute";
            case WARN -> "warn";
            default -> type.name().toLowerCase(Locale.ROOT);
        };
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
                if (punishment.getType() != type) {
                    continue;
                }
                String id = punishment.getId();
                if (id.toLowerCase(Locale.ROOT).startsWith(lower)) {
                    out.add(id);
                }
            }
            return out;
        }
        Bukkit.getOnlinePlayers().forEach(online -> {
            if (online.getName().toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(online.getName());
            }
        });
        return out;
    }
}
