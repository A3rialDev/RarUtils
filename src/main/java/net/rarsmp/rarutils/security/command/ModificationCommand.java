package net.rarsmp.rarutils.security.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.security.HackClientBlockerService;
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

public final class ModificationCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "&#FF5555&lSECURITY &#888888▶ ";

    private final RarUtils plugin;

    public ModificationCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        HackClientBlockerService service = plugin.getHackClientBlockerService();
        if (service == null) {
            send(sender, "&#FF5555Hack client blocker is not enabled.");
            return true;
        }
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "bypass", "add" -> {
                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }
                resolve(sender, args[1], (uuid, name) -> {
                    if (service.addBypass(uuid, name)) {
                        send(sender, "&#FF8C42" + name + " &#AAAAAAcan now join with any client modifications.");
                    } else {
                        send(sender, "&#FF8C42" + name + " &#AAAAAAis already on the bypass list.");
                    }
                });
            }
            case "remove" -> {
                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }
                resolve(sender, args[1], (uuid, name) -> {
                    if (service.removeBypass(uuid)) {
                        send(sender, "&#FF8C42" + name + " &#AAAAAAwas removed from the bypass list.");
                    } else {
                        send(sender, "&#FF8C42" + name + " &#AAAAAAis not on the bypass list.");
                    }
                });
            }
            case "list" -> {
                Map<UUID, String> entries = service.bypassEntries();
                if (entries.isEmpty()) {
                    send(sender, "&#AAAAAANobody is on the modification bypass list.");
                    return true;
                }
                send(sender, "&#AAAAAAModification bypass list &#888888(" + entries.size() + ")&#AAAAAA:");
                for (String name : entries.values()) {
                    send(sender, " &#FF8C42• &#FFFFFF" + name);
                }
            }
            default -> sendUsage(sender);
        }
        return true;
    }

    private interface Resolved {
        void accept(UUID uuid, String name);
    }

    private void resolve(CommandSender sender, String input, Resolved action) {
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            action.accept(online.getUniqueId(), online.getName());
            return;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(input);
        if (cached != null && cached.getUniqueId() != null) {
            action.accept(cached.getUniqueId(), cached.getName() != null ? cached.getName() : input);
            return;
        }
        send(sender, "&#FF5555Player not found: &#FFFFFF" + input + " &#888888(they must have joined before)");
    }

    private void sendUsage(CommandSender sender) {
        send(sender, "&#AAAAAAUsage: &#FF8C42/modification &#FFFFFFbypass|remove &#888888<player> &#AAAAAAor &#FFFFFFlist");
    }

    private static void send(CommandSender sender, String message) {
        sender.sendMessage(TextUtil.parse(PREFIX + message));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("bypass", "remove", "list"), args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("bypass") || args[0].equalsIgnoreCase("add"))) {
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            return filter(names, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
            HackClientBlockerService service = plugin.getHackClientBlockerService();
            if (service != null) {
                return filter(new ArrayList<>(service.bypassEntries().values()), args[1]);
            }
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
