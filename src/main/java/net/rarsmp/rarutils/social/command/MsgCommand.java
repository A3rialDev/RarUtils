package net.rarsmp.rarutils.social.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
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
import java.util.UUID;

public final class MsgCommand implements CommandExecutor, TabCompleter {

    private final RarUtils plugin;

    public MsgCommand(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "player-only");
            return true;
        }
        if (!player.hasPermission("rarutils.msg")) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-usage");
            return true;
        }

        if (PlayerMatchUtil.hasMultipleMatches(args[0])) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-multiple");
            return true;
        }

        Player target = PlayerMatchUtil.resolvePlayer(args[0]);
        if (target == null) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-not-found");
            return true;
        }

        String message = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        if (message.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-usage");
            return true;
        }

        deliver(plugin, player, target, message);
        return true;
    }

    static void deliver(RarUtils plugin, Player sender, Player target, String message) {
        if (sender.getUniqueId().equals(target.getUniqueId())) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "msg-self");
            SoundUtil.play(sender, plugin.getSocialConfig(), "fail");
            return;
        }

        if (plugin.getPlayerSettingsService().isEnabled(sender, "disable-msg")) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "msg-disabled-self");
            SoundUtil.play(sender, plugin.getSocialConfig(), "fail");
            return;
        }
        if (plugin.getPlayerSettingsService().isEnabled(target, "disable-msg")) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "msg-disabled-target",
                    "{player}", target.getName());
            SoundUtil.play(sender, plugin.getSocialConfig(), "fail");
            return;
        }

        var pm = plugin.getPrivateMessageService();
        UUID senderId = sender.getUniqueId();
        UUID targetId = target.getUniqueId();

        if (pm.isBlocked(senderId, targetId)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "msg-blocked-by-you",
                    "{player}", target.getName());
            SoundUtil.play(sender, plugin.getSocialConfig(), "fail");
            return;
        }
        if (pm.isBlocked(targetId, senderId)) {
            MessageUtil.sendFeature(sender, plugin.getSocialConfig(), "msg-blocked-by-them");
            SoundUtil.play(sender, plugin.getSocialConfig(), "fail");
            return;
        }

        pm.setLastPartner(senderId, targetId);
        pm.setLastPartner(targetId, senderId);

        sendFormatted(sender, plugin.getSocialConfig().getString("messages.msg-sent.message",
                "&#888888[&7To &#FFFFFF{player}&#888888] &#AAAAAA{message}")
                .replace("{player}", target.getName())
                .replace("{message}", message));
        sendFormatted(target, plugin.getSocialConfig().getString("messages.msg-received.message",
                "&#888888[&7From &#FFFFFF{player}&#888888] &#FFFFFF{message}")
                .replace("{player}", sender.getName())
                .replace("{message}", message));

        SoundUtil.play(sender, plugin.getSocialConfig(), "msg-send");
        SoundUtil.play(target, plugin.getSocialConfig(), "msg-receive");
    }

    private static void sendFormatted(Player player, String raw) {
        player.sendMessage(TextUtil.parse(raw));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender.hasPermission("rarutils.msg")) {
            return PlayerMatchUtil.matchNames(args[0]);
        }
        return Collections.emptyList();
    }
}
