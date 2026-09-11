package net.rarsmp.rarutils.bounty.command;



import net.rarsmp.rarutils.RarUtils;

import net.rarsmp.rarutils.economy.EconomyAmountParser;

import net.rarsmp.rarutils.spoof.SpoofPlayerService.SpoofPlayer;

import net.rarsmp.rarutils.util.MessageUtil;

import net.rarsmp.rarutils.util.PlayerMatchUtil;

import net.rarsmp.rarutils.util.SpoofPlayerUtil;

import net.rarsmp.rarutils.util.TabCompleteUtil;

import org.bukkit.Bukkit;

import org.bukkit.OfflinePlayer;

import org.bukkit.command.Command;

import org.bukkit.command.CommandExecutor;

import org.bukkit.command.CommandSender;

import org.bukkit.command.TabCompleter;

import org.bukkit.entity.Player;

import org.jetbrains.annotations.NotNull;

import org.jetbrains.annotations.Nullable;



import java.util.Collections;

import java.util.List;

import java.util.UUID;



public final class BountyCommand implements CommandExecutor, TabCompleter {



    private final RarUtils plugin;



    public BountyCommand(RarUtils plugin) {

        this.plugin = plugin;

    }



    @Override

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,

                             @NotNull String label, @NotNull String[] args) {

        if (!(sender instanceof Player player)) {

            MessageUtil.sendFeature(sender, plugin.getBountiesConfig(), "player-only");

            return true;

        }

        if (plugin.getBountyService() == null || plugin.getBountyGuiService() == null) {

            return true;

        }



        if (args.length == 0 || args[0].equalsIgnoreCase("list") || args[0].equalsIgnoreCase("gui")) {

            plugin.getBountyGuiService().open(player, 0, "");

            return true;

        }



        if (args[0].equalsIgnoreCase("add")) {

            if (args.length < 3) {

                MessageUtil.sendFeature(player, plugin.getBountiesConfig(), "add-usage");

                return true;

            }

            Double amount = EconomyAmountParser.parse(args[2]);

            if (amount == null || amount <= 0.0) {

                MessageUtil.sendFeature(player, plugin.getBountiesConfig(), "invalid-amount");

                return true;

            }



            SpoofPlayer bot = SpoofPlayerUtil.find(plugin, args[1]);

            if (bot != null) {

                if (bot.uuid().equals(player.getUniqueId())) {

                    MessageUtil.sendFeature(player, plugin.getBountiesConfig(), "self-bounty");

                    return true;

                }

                sendFakePlaced(player, bot.name(), amount);

                return true;

            }



            UUID targetUuid = resolveUuid(args[1]);

            if (targetUuid == null) {

                MessageUtil.sendFeature(player, plugin.getBountiesConfig(), "player-not-found");

                return true;

            }

            String name = resolveName(targetUuid, args[1]);

            plugin.getBountyService().addBounty(player, targetUuid, name, amount);

            return true;

        }



        MessageUtil.sendFeature(player, plugin.getBountiesConfig(), "usage");

        return true;

    }



    private void sendFakePlaced(Player player, String targetName, double amount) {

        var economy = plugin.getEconomyService();

        String formatted = economy != null ? economy.format(amount) : String.valueOf(amount);

        MessageUtil.sendFeature(player, plugin.getBountiesConfig(), "placed",

                "{player}", targetName, "{amount}", formatted, "{total}", formatted);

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



    @Override

    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,

                                                @NotNull String alias, @NotNull String[] args) {

        if (!(sender instanceof Player)) {

            return Collections.emptyList();

        }

        if (args.length == 1) {

            return TabCompleteUtil.filter(TabCompleteUtil.arg(args, 0), "add", "list", "gui");

        }

        if (args.length == 2 && args[0].equalsIgnoreCase("add")) {

            return PlayerMatchUtil.matchNames(args[1], plugin);

        }

        if (args.length == 3 && args[0].equalsIgnoreCase("add")) {

            return EconomyAmountParser.tabComplete(args[2]);

        }

        return Collections.emptyList();

    }

}

