package net.rarsmp.rarutils.social.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.social.PlayerPresenceRepository;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.Bukkit;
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

public final class FindPlayerCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public FindPlayerCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.findplayer", label)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "no-permission");
            return true;
        }
        if (args.length < 1) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "findplayer-usage");
            return true;
        }

        String targetInput = args[0];
        if (PlayerMatchUtil.hasMultipleMatches(targetInput)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-multiple");
            return true;
        }

        plugin.getPlayerPresenceService().findPlayer(targetInput).thenAccept(result ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (result.isEmpty()) {
                        MessageUtil.sendFeature(player, plugin.getSocialConfig(), "findplayer-not-found",
                                "{player}", targetInput);
                        return;
                    }
                    PlayerPresenceRepository.PresenceRecord record = result.get();
                    String serverLabel = plugin.getPlayerPresenceService().formatServerLabel(record.server());
                    boolean onlineHere = Bukkit.getPlayer(record.uuid()) != null;
                    String key = onlineHere ? "findplayer-online-local" : "findplayer-offline";
                    if (onlineHere && !record.server().equalsIgnoreCase(plugin.getPlayerPresenceService().currentServerName())) {
                        key = "findplayer-online-network";
                    }
                    MessageUtil.sendFeature(player, plugin.getSocialConfig(), key,
                            "{player}", record.name(),
                            "{server}", serverLabel);
                }));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("rarutils.findplayer")) {
            return plugin.getPlayerPresenceService().tabCompleteNames(args[0]);
        }
        return Collections.emptyList();
    }
}
