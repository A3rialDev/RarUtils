package net.rarsmp.rarutils.spoof;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class SpoofCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "&#FF9500&lSPOOF &#888888▶ ";

    private final RarUtils plugin;
    private final SpoofGui gui;

    public SpoofCommand(RarUtils plugin) {
        this.plugin = plugin;
        this.gui = new SpoofGui(plugin);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.spoof")) {
            sender.sendMessage(TextUtil.parse(PREFIX + "&cYou do not have permission."));
            return true;
        }
        SpoofPlayerService service = plugin.getSpoofPlayerService();
        if (service == null || !service.isSupported()) {
            sender.sendMessage(TextUtil.parse(PREFIX + "&cSpoof players need the PacketEvents plugin installed."));
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add" -> {
                int amount = parseAmount(args, 1);
                if (amount <= 0) {
                    sender.sendMessage(TextUtil.parse(PREFIX + "&cUsage: /spoof add <amount>"));
                    return true;
                }
                int added = service.add(amount);
                sender.sendMessage(TextUtil.parse(PREFIX + "&fAdded &#FF9500" + added
                        + " &fspoofed players &7(now " + service.count() + ")"));
            }
            case "remove" -> {
                int amount = parseAmount(args, 1);
                if (amount <= 0) {
                    sender.sendMessage(TextUtil.parse(PREFIX + "&cUsage: /spoof remove <amount>"));
                    return true;
                }
                int removed = service.remove(amount);
                sender.sendMessage(TextUtil.parse(PREFIX + "&fRemoved &#FF9500" + removed
                        + " &fspoofed players &7(now " + service.count() + ")"));
            }
            case "clear" -> {
                int removed = service.clear();
                sender.sendMessage(TextUtil.parse(PREFIX + "&fCleared &#FF9500" + removed + " &fspoofed players."));
            }
            case "count" -> sender.sendMessage(TextUtil.parse(PREFIX + "&#FF9500" + service.count()
                    + " &fspoofed players active &7(" + service.bodyCount() + " bodies at spawn)"));
            case "gui", "settings" -> {
                if (sender instanceof org.bukkit.entity.Player player) {
                    gui.open(player);
                } else {
                    sender.sendMessage(TextUtil.parse(PREFIX + "&cThe GUI is player-only."));
                }
            }
            case "chat" -> {
                boolean enable = args.length < 2 || "on".equalsIgnoreCase(args[1]);
                service.setChatEnabled(enable);
                sender.sendMessage(TextUtil.parse(PREFIX + "&fBot chat " + (enable ? "&#55FF55enabled" : "&#FF5555disabled")));
            }
            case "visible" -> {
                boolean enable = args.length < 2 || "on".equalsIgnoreCase(args[1]);
                // Route through the preset system so the GUI's LOW/MEDIUM/HIGH stays in sync.
                service.setVisibilityLevel(enable
                        ? SpoofPlayerService.Visibility.HIGH : SpoofPlayerService.Visibility.MEDIUM);
                sender.sendMessage(TextUtil.parse(PREFIX + "&fBot bodies " + (enable
                        ? "&#55FF55visible &7(walking around spawn)" : "&#FF5555invisible &7(tab + chat only)")));
            }
            case "list" -> {
                if (service.count() == 0) {
                    sender.sendMessage(TextUtil.parse(PREFIX + "&7No spoofed players active."));
                    return true;
                }
                String names = service.list().stream()
                        .limit(40)
                        .map(bot -> bot.name() + " &8(" + bot.rankKey() + ")&f")
                        .collect(Collectors.joining("&7, &f"));
                String more = service.count() > 40 ? " &7… and " + (service.count() - 40) + " more" : "";
                sender.sendMessage(TextUtil.parse(PREFIX + "&f" + names + more));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private static int parseAmount(String[] args, int index) {
        if (args.length <= index) {
            return -1;
        }
        try {
            return Math.min(1000, Integer.parseInt(args[index]));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.parse(PREFIX + "&fSpoof player system"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof add <n> &7— add fake players to tab"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof remove <n> &7— remove some"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof clear &7— remove all"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof list &7— show active fakes"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof count &7— how many are active"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof gui &7— settings menu (chat, pace, bodies)"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof chat on|off &7— toggle bot chat"));
        sender.sendMessage(TextUtil.parse("&#FF9500/spoof visible on|off &7— bodies walking at spawn"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("add", "remove", "clear", "list", "count", "gui", "chat", "visible");
        }
        if (args.length == 2 && ("add".equalsIgnoreCase(args[0]) || "remove".equalsIgnoreCase(args[0]))) {
            return List.of("10", "50", "100", "200");
        }
        if (args.length == 2 && ("chat".equalsIgnoreCase(args[0]) || "visible".equalsIgnoreCase(args[0]))) {
            return List.of("on", "off");
        }
        return List.of();
    }
}
