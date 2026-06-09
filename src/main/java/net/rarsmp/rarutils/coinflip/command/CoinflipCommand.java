package net.rarsmp.rarutils.coinflip.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class CoinflipCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public CoinflipCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getCoinflipConfig(), "player-only");
            return true;
        }

        if (args.length == 0) {
            plugin.getCoinflipGuiService().openList(player, 0);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "create" -> handleCreate(player, args);
            case "delete" -> handleDelete(player);
            case "toggle" -> handleToggle(player);
            case "list" -> {
                plugin.getCoinflipGuiService().openList(player, 0);
                yield true;
            }
            default -> {
                MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "usage");
                yield true;
            }
        };
    }

    private boolean handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "usage");
            return true;
        }
        if (plugin.getCoinflipService().hasActive(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "already-active");
            return true;
        }
        double amount;
        try {
            amount = Double.parseDouble(args[1]);
        } catch (NumberFormatException ex) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "invalid-amount");
            return true;
        }
        EconomyService economy = plugin.getEconomyService();
        if (economy == null || amount <= 0) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "invalid-amount");
            return true;
        }
        if (!economy.hasBalance(player.getUniqueId(), amount)) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "insufficient",
                    "{amount}", economy.format(amount));
            return true;
        }
        if (!plugin.getCoinflipService().create(player, amount)) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "already-active");
            return true;
        }
        plugin.getCoinflipGuiService().openList(player, 0);
        return true;
    }

    private boolean handleDelete(Player player) {
        if (!plugin.getCoinflipService().delete(player)) {
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "no-active");
            return true;
        }
        return true;
    }

    private boolean handleToggle(Player player) {
        boolean enabled = plugin.getCoinflipService().toggleBroadcasts(player.getUniqueId());
        MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), enabled ? "toggle-on" : "toggle-off");
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filterStartsWith(args[0], "create", "delete", "toggle", "list");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("create")) {
            return filterStartsWith(args[1], "50", "100", "250", "500", "1000", "2500", "5000",
                    "10000", "25000", "50000", "100000");
        }
        return Collections.emptyList();
    }

    private static List<String> filterStartsWith(String input, String... options) {
        String prefix = input == null ? "" : input.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }
}
