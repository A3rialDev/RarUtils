package net.rarsmp.rarutils.punish.command;

import net.rarsmp.rarutils.RarUtils;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /punishmentbypass — ops-only control of true punishment immunity. */
public final class PunishmentBypassCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "&#FF0000&lIMMUNITY &#888888▶ ";

    private final RarUtils plugin;

    public PunishmentBypassCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Only server operators may touch punishment immunity.
        if (!sender.isOp()) {
            send(sender, "&#FF5555Only server operators can manage punishment immunity.");
            return true;
        }
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("list")) {
            Map<UUID, Boolean> overrides = plugin.getPunishmentBypassService().overrides();
            send(sender, "&#AAAAAAImmunity overrides &#888888(ops are immune by default):");
            if (overrides.isEmpty()) {
                send(sender, " &#888888none — every op is immune, nobody else is.");
                return true;
            }
            for (Map.Entry<UUID, Boolean> entry : overrides.entrySet()) {
                OfflinePlayer p = Bukkit.getOfflinePlayer(entry.getKey());
                String name = p.getName() != null ? p.getName() : entry.getKey().toString();
                String state = entry.getValue() ? "&#55FF55immune" : "&#FF5555NOT immune";
                send(sender, " &#FF0000• &#FFFFFF" + name + " &#888888— " + state);
            }
            return true;
        }

        boolean remove = sub.equals("remove") || sub.equals("off");
        int nameIndex = remove ? 1 : 0;
        if (remove && args.length < 2) {
            sendUsage(sender);
            return true;
        }
        String targetName = args[nameIndex];

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
        if (!target.hasPlayedBefore() && Bukkit.getPlayerExact(targetName) == null) {
            send(sender, "&#FF5555Player not found: &#FFFFFF" + targetName);
            return true;
        }
        UUID uuid = target.getUniqueId();
        String name = target.getName() != null ? target.getName() : targetName;
        boolean currentlyOp = target.isOp();

        if (remove) {
            if (plugin.getPunishmentBypassService().revoke(uuid, currentlyOp)) {
                send(sender, "&#FFFFFF" + name + " &#AAAAAAis no longer immune to punishments.");
            } else {
                send(sender, "&#FFFFFF" + name + " &#AAAAAAwas not immune.");
            }
        } else {
            if (plugin.getPunishmentBypassService().grant(uuid, currentlyOp)) {
                send(sender, "&#FFFFFF" + name + " &#AAAAAAis now immune to all punishments (ban, mute, voice).");
            } else {
                send(sender, "&#FFFFFF" + name + " &#AAAAAAis already immune.");
            }
        }
        return true;
    }

    private void sendUsage(CommandSender sender) {
        send(sender, "&#AAAAAAUsage:");
        send(sender, " &#FF0000/punishmentbypass &#FFFFFF<player> &#888888— grant immunity");
        send(sender, " &#FF0000/punishmentbypass remove &#FFFFFF<player> &#888888— remove immunity (incl. yourself)");
        send(sender, " &#FF0000/punishmentbypass list &#888888— show overrides");
    }

    private static void send(CommandSender sender, String message) {
        sender.sendMessage(TextUtil.parse(PREFIX + message));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("remove", "list"));
            for (Player online : Bukkit.getOnlinePlayers()) {
                options.add(online.getName());
            }
            return filter(options, args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("remove") || args[0].equalsIgnoreCase("off"))) {
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            return filter(names, args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
