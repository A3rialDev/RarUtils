package net.rarsmp.rarutils.duel.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.duel.DuelArenaService;
import net.rarsmp.rarutils.duel.DuelStatsService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TabCompleteUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class DuelCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public DuelCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getDuelConfig(), "player-only");
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "accept" -> {
                plugin.getDuelService().accept(player);
                yield true;
            }
            case "deny" -> {
                plugin.getDuelService().deny(player);
                yield true;
            }
            case "cancel" -> {
                plugin.getDuelService().cancel(player);
                yield true;
            }
            case "stats" -> {
                sendStats(player);
                yield true;
            }
            case "queue" -> {
                if (args.length >= 2 && args[1].equalsIgnoreCase("leave")) {
                    plugin.getDuelService().leaveQueue(player);
                } else if (args.length >= 2 && args[1].equalsIgnoreCase("join")) {
                    plugin.getDuelService().joinQueue(player);
                } else if (plugin.getDuelService().isQueued(player.getUniqueId())) {
                    plugin.getDuelService().leaveQueue(player);
                } else {
                    plugin.getDuelGuiService().openQueue(player);
                }
                yield true;
            }
            case "join" -> {
                plugin.getDuelService().joinQueue(player);
                yield true;
            }
            case "leave" -> {
                plugin.getDuelService().leaveQueue(player);
                yield true;
            }
            case "create" -> {
                handleCreate(player, args);
                yield true;
            }
            case "setarena" -> {
                handleSetArena(player, args);
                yield true;
            }
            case "set" -> {
                if (args.length >= 2 && args[1].equalsIgnoreCase("arena")) {
                    handleSetArena(player, args);
                } else {
                    MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-usage");
                }
                yield true;
            }
            default -> handleChallenge(player, args);
        };
    }

    private void sendHelp(Player player) {
        for (String line : plugin.getDuelConfig().getStringList("help.lines")) {
            player.sendMessage(TextUtil.parse(line));
        }
    }

    private void sendStats(Player player) {
        DuelStatsService stats = plugin.getDuelStatsService();
        if (stats == null) {
            return;
        }
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), "stats",
                "{wins}", String.valueOf(stats.wins(player.getUniqueId())),
                "{losses}", String.valueOf(stats.losses(player.getUniqueId())),
                "{percent}", String.valueOf(stats.winPercent(player.getUniqueId())));
    }

    private void handleCreate(Player player, String[] args) {
        if (!player.hasPermission("rarutils.duel.admin")) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "no-permission");
            return;
        }
        DuelArenaService arenas = plugin.getDuelArenaService();
        if (arenas == null) {
            return;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-create-usage");
            return;
        }
        arenas.createArena(player, args[1]);
    }

    private void handleSetArena(Player player, String[] args) {
        if (!player.hasPermission("rarutils.duel.admin")) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "no-permission");
            return;
        }
        DuelArenaService arenas = plugin.getDuelArenaService();
        if (arenas == null) {
            return;
        }
        String[] normalized = normalizeSetArenaArgs(args);
        if (normalized.length == 1) {
            arenas.setArenaWorld(player);
            return;
        }
        if (normalized.length >= 3) {
            String arenaName = normalized[1];
            String point = normalized[2].toLowerCase(Locale.ROOT);
            if (point.equals("pos1") || point.equals("1")) {
                arenas.setPosition(player, arenaName, 1);
            } else if (point.equals("pos2") || point.equals("2")) {
                arenas.setPosition(player, arenaName, 2);
            } else {
                MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-usage");
            }
        } else {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-usage");
        }
    }

    private static String[] normalizeSetArenaArgs(String[] args) {
        if (args.length >= 2 && args[0].equalsIgnoreCase("set") && args[1].equalsIgnoreCase("arena")) {
            String[] normalized = new String[args.length - 1];
            normalized[0] = "setarena";
            System.arraycopy(args, 2, normalized, 1, args.length - 2);
            return normalized;
        }
        return args;
    }

    private boolean handleChallenge(Player challenger, String[] args) {
        if (PlayerMatchUtil.hasMultipleMatches(args[0], plugin)) {
            MessageUtil.sendFeature(challenger, plugin.getDuelConfig(), "offline");
            SoundUtil.playError(challenger, plugin.getDuelConfig());
            return true;
        }
        Player target = PlayerMatchUtil.resolvePlayer(args[0]);
        if (target == null) {
            var bot = SpoofPlayerUtil.find(plugin, args[0]);
            if (bot != null) {
                MessageUtil.sendFeature(challenger, plugin.getDuelConfig(), "sent", "{player}", bot.name());
                return true;
            }
            MessageUtil.sendFeature(challenger, plugin.getDuelConfig(), "offline");
            SoundUtil.playError(challenger, plugin.getDuelConfig());
            return true;
        }
        plugin.getDuelService().challenge(challenger, target);
        return true;
    }

    private static final String[] PLAYER_SUBCOMMANDS = {
            "accept", "deny", "cancel", "queue", "join", "leave", "stats", "create", "setarena", "set"
    };

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            String partial = TabCompleteUtil.arg(args, 0);
            List<String> subs = TabCompleteUtil.filter(partial, PLAYER_SUBCOMMANDS);
            if (!partial.isEmpty() && !TabCompleteUtil.isExactSubcommand(partial, PLAYER_SUBCOMMANDS)) {
                subs.addAll(PlayerMatchUtil.matchNames(partial, plugin));
            }
            return subs;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("create") && sender.hasPermission("rarutils.duel.admin")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 1),
                    plugin.getDuelArenaService() != null
                            ? plugin.getDuelArenaService().arenaNames()
                            : List.of());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("set") && sender.hasPermission("rarutils.duel.admin")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 1), "arena");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("setarena") && sender.hasPermission("rarutils.duel.admin")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 1),
                    plugin.getDuelArenaService() != null
                            ? plugin.getDuelArenaService().arenaNames()
                            : List.of());
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("setarena") && sender.hasPermission("rarutils.duel.admin")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 2), "pos1", "pos2");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set") && args[1].equalsIgnoreCase("arena")
                && sender.hasPermission("rarutils.duel.admin")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 2),
                    plugin.getDuelArenaService() != null
                            ? plugin.getDuelArenaService().arenaNames()
                            : List.of());
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("set") && args[1].equalsIgnoreCase("arena")
                && sender.hasPermission("rarutils.duel.admin")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 3), "pos1", "pos2");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("queue")) {
            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 1), "join", "leave");
        }
        return Collections.emptyList();
    }
}
