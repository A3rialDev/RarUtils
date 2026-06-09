package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.CapsNormalizeResult;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public final class ChatFilterListener implements Listener {

    private final RarUtils plugin;
    private final ChatFilterService chatFilterService;

    public ChatFilterListener(RarUtils plugin) {
        this.plugin = plugin;
        this.chatFilterService = plugin.getChatFilterService();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();

        if (plugin.getPunishmentManager() != null && !plugin.bypassesMutes(player)) {
            var mute = plugin.getPunishmentManager().getActiveMute(player.getUniqueId());
            if (mute != null) {
                event.setCancelled(true);
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    String playerDuration = mute.isPermanent()
                            ? plugin.getPunishMessageService().get("duration.permanent")
                            : net.rarsmp.rarutils.punish.Punishment.formatDuration(
                                    Math.max(0, mute.getExpiresAt() - System.currentTimeMillis()));
                    player.sendMessage(plugin.getPunishMessageService().getComponent(
                            "mute-issued-player",
                            "reason", mute.getReason(),
                            "duration", playerDuration,
                            "id", mute.getId()));
                });
                return;
            }
        }

        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        if (plain.isBlank()) {
            return;
        }

        if (chatFilterService.isOnChatCooldown(player)) {
            event.setCancelled(true);
            sendChatCooldownWarning(player);
            return;
        }

        if (chatFilterService.isSimilarRepeat(player, plain)) {
            event.setCancelled(true);
            warnSimilarMessage(player);
            return;
        }

        var blocked = chatFilterService.findBlockedWord(plain);
        if (blocked.isPresent()) {
            event.setCancelled(true);
            chatFilterService.logViolation(player, blocked.get(), plain);
            warnBlockedWord(player);
            chatFilterService.markChatted(player);
            return;
        }

        CapsNormalizeResult capsResult = chatFilterService.normalizeCaps(plain);
        if (!capsResult.message().equals(plain)) {
            event.message(TextUtil.parse(capsResult.message()));
        }
        if (capsResult.warnAllCaps()) {
            warnCapsLock(player);
        }

        chatFilterService.rememberMessage(player, plain);
        chatFilterService.markChatted(player);
    }

    private void warnSimilarMessage(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection section = config.getConfigurationSection("similar-messages");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = section != null
                ? section.getString("message", "{prefix} &#FF5555Please do not send repeated or similar messages.")
                : "{prefix} &#FF5555Please do not send repeated or similar messages.";
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "BOTH"))
                : MessageDelivery.BOTH;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, body, delivery);
            SoundUtil.play(player, section != null ? section : config, "sound");
        });
    }

    private void warnCapsLock(Player player) {
        if (!chatFilterService.canCapsWarn(player)) {
            return;
        }
        chatFilterService.markCapsWarned(player);
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection capsWarning = config.getConfigurationSection("caps.all-caps-warning");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = capsWarning != null
                ? capsWarning.getString("message", "{prefix} &#FF5555Please refrain from using Caps lock.")
                : "{prefix} &#FF5555Please refrain from using Caps lock.";
        MessageDelivery delivery = capsWarning != null
                ? MessageDelivery.fromConfig(capsWarning.getString("delivery", "CHAT"))
                : MessageDelivery.CHAT;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, body, delivery);
            SoundUtil.play(player, capsWarning != null ? capsWarning : config, "sound");
        });
    }

    private void sendChatCooldownWarning(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection spam = config.getConfigurationSection("spam");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (chatFilterService.canSendSpamWarning(player)) {
                chatFilterService.markSpamWarned(player);
                String body = spam != null
                        ? spam.getString("message", "{prefix} &#FFFFFFPlease wait &#2ba9fb{time}&#FFFFFF.")
                        : "{prefix} &#FFFFFFPlease wait &#2ba9fb{time}&#FFFFFF.";
                body = body.replace("{time}", chatFilterService.remainingChatCooldownFormatted(player));
                MessageDelivery delivery = spam != null
                        ? MessageDelivery.fromConfig(spam.getString("delivery", "CHAT"))
                        : MessageDelivery.CHAT;
                MessageUtil.sendPrefixed(player, prefix, body, delivery);
            }
            playFilterSound(player, config);
        });
    }

    private void warnBlockedWord(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection warning = config.getConfigurationSection("warning");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = warning != null
                ? warning.getString("message", "{prefix} &#FF5555This word is against the rules.")
                : "{prefix} &#FF5555This word is against the rules.";
        MessageDelivery delivery = warning != null
                ? MessageDelivery.fromConfig(warning.getString("delivery", "CHAT"))
                : MessageDelivery.CHAT;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, body, delivery);
            playFilterSound(player, config);
        });
    }

    private void playFilterSound(Player player, FileConfiguration config) {
        ConfigurationSection warning = config.getConfigurationSection("warning");
        SoundUtil.play(player, warning != null ? warning : config, "sound");
    }
}
