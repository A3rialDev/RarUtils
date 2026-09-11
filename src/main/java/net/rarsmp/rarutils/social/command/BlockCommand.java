package net.rarsmp.rarutils.social.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import net.rarsmp.rarutils.util.SoundUtil;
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

public final class BlockCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public BlockCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "player-only");
            return true;
        }
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.msg.block", label)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "no-permission");
            return true;
        }
        if (args.length < 1) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "block-usage");
            return true;
        }

        OfflinePlayer target = resolveTarget(args[0]);
        if (target == null) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-not-found");
            return true;
        }

        UUID targetId = target.getUniqueId();
        if (targetId.equals(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "block-self");
            SoundUtil.play(player, plugin.getSocialConfig(), "fail");
            return true;
        }

        if (plugin.getPrivateMessageService().isBlocked(player.getUniqueId(), targetId)) {
            String name = target.getName() != null ? target.getName() : args[0];
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "block-already", "{player}", name);
            SoundUtil.play(player, plugin.getSocialConfig(), "fail");
            return true;
        }

        plugin.getPrivateMessageService().block(player.getUniqueId(), targetId);
        String name = target.getName() != null ? target.getName() : args[0];
        MessageUtil.sendFeature(player, plugin.getSocialConfig(), "block-added", "{player}", name);
        SoundUtil.play(player, plugin.getSocialConfig(), "success");
        return true;
    }

    private OfflinePlayer resolveTarget(String input) {
        if (PlayerMatchUtil.hasMultipleMatches(input, plugin)) {
            return null;
        }
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online;
        }
        var bot = SpoofPlayerUtil.find(plugin, input);
        if (bot != null) {
            return Bukkit.getOfflinePlayer(bot.uuid());
        }
        return plugin.getPrivateMessageService().resolveOffline(input);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender instanceof Player player
                && PlayerCommandAccess.canUse(player, plugin, "rarutils.msg.block", alias)) {
            return SpoofPlayerUtil.matchNames(plugin, args[0]);
        }
        return Collections.emptyList();
    }
}
