package net.rarsmp.rarutils.economy.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyAmountParser;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class EcoCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public EcoCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("rarutils.eco")) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-usage");
            return true;
        }

        String action = args[0].toLowerCase(Locale.ROOT);
        String playerName = args[1];
        UUID targetUuid = resolveUuid(playerName);
        if (targetUuid == null) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-player-not-found", "{player}", playerName);
            return true;
        }
        String resolvedName = resolveName(targetUuid, playerName);

        return switch (action) {
            case "balance", "bal" -> handleBalance(sender, targetUuid, resolvedName);
            case "set" -> handleSet(sender, targetUuid, resolvedName, args);
            case "give", "add" -> handleGive(sender, targetUuid, resolvedName, args);
            case "take", "remove" -> handleTake(sender, targetUuid, resolvedName, args);
            default -> {
                MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-usage");
                yield true;
            }
        };
    }

    private boolean handleBalance(CommandSender sender, UUID targetUuid, String name) {
        double balance = plugin.getEconomyService().getBalance(targetUuid);
        MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-balance-other",
                "{player}", name, "{balance}", plugin.getEconomyService().format(balance));
        return true;
    }

    private boolean handleSet(CommandSender sender, UUID targetUuid, String name, String[] args) {
        if (!sender.hasPermission("rarutils.eco.set")) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "no-permission");
            return true;
        }
        if (args.length < 3) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-set-usage");
            return true;
        }
        Double amount = parseAmount(args[2]);
        if (amount == null || amount < 0.0) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-invalid-amount");
            return true;
        }
        plugin.getEconomyService().adminSetBalance(targetUuid, name, amount, actorUuid(sender), actorName(sender));
        MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-set-success",
                "{player}", name, "{balance}", plugin.getEconomyService().format(amount));
        return true;
    }

    private boolean handleGive(CommandSender sender, UUID targetUuid, String name, String[] args) {
        if (!sender.hasPermission("rarutils.eco.give")) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "no-permission");
            return true;
        }
        if (args.length < 3) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-give-usage");
            return true;
        }
        Double amount = parseAmount(args[2]);
        if (amount == null || amount <= 0.0) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-invalid-amount");
            return true;
        }
        plugin.getEconomyService().adminGiveBalance(targetUuid, name, amount, actorUuid(sender), actorName(sender));
        MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-give-success",
                "{player}", name, "{amount}", plugin.getEconomyService().format(amount));
        return true;
    }

    private boolean handleTake(CommandSender sender, UUID targetUuid, String name, String[] args) {
        if (!sender.hasPermission("rarutils.eco.take")) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "no-permission");
            return true;
        }
        if (args.length < 3) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-take-usage");
            return true;
        }
        Double amount = parseAmount(args[2]);
        if (amount == null || amount <= 0.0) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-invalid-amount");
            return true;
        }
        if (!plugin.getEconomyService().adminTakeBalance(targetUuid, name, amount, actorUuid(sender), actorName(sender))) {
            MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-take-insufficient", "{player}", name);
            return true;
        }
        MessageUtil.sendFeature(sender, plugin.getEconomyConfig(), "eco-take-success",
                "{player}", name, "{amount}", plugin.getEconomyService().format(amount));
        return true;
    }

    private UUID resolveUuid(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline.getUniqueId();
        }
        return null;
    }

    private String resolveName(UUID uuid, String fallback) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        return offline.getName() != null ? offline.getName() : fallback;
    }

    private UUID actorUuid(CommandSender sender) {
        return sender instanceof Player player ? player.getUniqueId() : new UUID(0, 0);
    }

    private String actorName(CommandSender sender) {
        return sender instanceof Player player ? player.getName() : "Console";
    }

    private Double parseAmount(String raw) {
        return EconomyAmountParser.parse(raw);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return partial(args[0], List.of("balance", "set", "give", "take"));
        }
        if (args.length == 2) {
            return PlayerMatchUtil.matchNames(args[1]);
        }
        if (args.length == 3) {
            String action = args[0].toLowerCase(Locale.ROOT);
            if (action.equals("set") || action.equals("give") || action.equals("add")
                    || action.equals("take") || action.equals("remove")) {
                return EconomyAmountParser.tabComplete(args[2]);
            }
        }
        return List.of();
    }

    private List<String> partial(String input, List<String> options) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(option);
            }
        }
        return out;
    }
}
