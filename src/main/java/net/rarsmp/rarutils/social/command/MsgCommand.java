package net.rarsmp.rarutils.social.command;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SpoofPlayerUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.msg", label)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "no-permission");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-usage");
            return true;
        }

        if (PlayerMatchUtil.hasMultipleMatches(args[0], plugin)) {
            MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-multiple");
            return true;
        }

        Player target = PlayerMatchUtil.resolvePlayer(args[0]);
        if (target == null) {
            var bot = SpoofPlayerUtil.find(plugin, args[0]);
            if (bot != null) {
                String botMessage = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
                if (botMessage.isEmpty()) {
                    MessageUtil.sendFeature(player, plugin.getSocialConfig(), "msg-usage");
                    return true;
                }
                sendPrivateLine(plugin, player, "msg-sent", bot.name(), botMessage);
                SoundUtil.play(player, plugin.getSocialConfig(), "msg-send");
                return true;
            }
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
        deliver(plugin, sender, target, message, false);
    }

    static void deliver(RarUtils plugin, Player sender, Player target, String message, boolean reply) {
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

        if (plugin.getMuteEnforcementService() != null && !plugin.bypassesMutes(sender)
                && plugin.getMuteEnforcementService().isChatMuted(sender)) {
            plugin.getMuteEnforcementService().showChatMuteScreen(sender);
            return;
        }

        ChatFilterService chatFilter = plugin.getChatFilterService();
        String outgoing = message;
        if (chatFilter != null) {
            Optional<String> filtered = chatFilter.processOutgoingMessage(sender, message);
            if (filtered.isEmpty()) {
                return;
            }
            outgoing = filtered.get();
        }

        pm.setLastPartner(senderId, targetId);
        pm.setLastPartner(targetId, senderId);

        sendPrivateLine(plugin, sender, reply ? "reply-sent" : "msg-sent", target.getName(), outgoing);
        sendPrivateLine(plugin, target, reply ? "reply-received" : "msg-received", sender.getName(), outgoing);

        SoundUtil.play(sender, plugin.getSocialConfig(), "msg-send");
        SoundUtil.play(target, plugin.getSocialConfig(), "msg-receive");
    }

    private static void sendPrivateLine(RarUtils plugin, Player recipient, String messageKey,
                                        String playerName, String message) {
        FileConfiguration config = plugin.getSocialConfig();
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        if (section == null) {
            return;
        }
        String body = section.getString("message", "")
                .replace("{player}", playerName)
                .replace("{message}", message);
        boolean reply = messageKey.startsWith("reply-");
        String prefixKey = reply ? "reply-prefix" : "msg-prefix";
        String fallback = reply ? "&#55AAFF&lREPLY &#888888▶" : "&#55AAFF&lMSG &#888888▶";
        String linePrefix = TextUtil.normalizePrefix(config.getString(prefixKey, fallback));
        MessageDelivery delivery = MessageDelivery.fromConfig(section.getString("delivery", "CHAT"));
        MessageUtil.sendPrefixed(recipient, linePrefix, body, delivery, messageKey);
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1 && sender instanceof Player player
                && PlayerCommandAccess.canUse(player, plugin, "rarutils.msg", alias)) {
            return PlayerMatchUtil.matchNames(args[0], plugin);
        }
        return Collections.emptyList();
    }
}
