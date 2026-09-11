package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enforces chat mutes across chat, voice, signs, anvils, and books.
 * Chat typing: full mute details in chat + actionbar.
 * Voice talk: appeal reminder on actionbar only.
 */
public final class MuteEnforcementService {

    private final RarUtils plugin;
    private final Map<UUID, Long> lastChatTypingFeedbackAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastVoiceTalkFeedbackAt = new ConcurrentHashMap<>();

    public MuteEnforcementService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
    }

    public void stop() {
    }

    public Punishment getActiveChatMute(Player player) {
        if (player == null || plugin.getPunishmentManager() == null || plugin.bypassesMutes(player)) {
            return null;
        }
        Punishment mute = plugin.getPunishmentManager().getActiveMute(player.getUniqueId());
        if (mute == null || mute.isExpired()) {
            return null;
        }
        return mute;
    }

    public boolean isChatMuted(Player player) {
        if (getActiveChatMute(player) != null) {
            return true;
        }
        // Voice-only mutes also block chat — a muted player cannot communicate at all
        return player != null && !plugin.bypassesMutes(player) && isVoiceOnlyMuted(player);
    }

    /** Muted player tried to type in chat, /msg, sign, book, or anvil. */
    public void showChatMuteScreen(Player player) {
        notifyChatTypingBlocked(player);
    }

    /** Muted player tried to talk in voice chat — short action bar only, throttled (default 30s). */
    public void notifyVoiceTalkBlocked(Player player) {
        if (player == null || !tryAcquireVoiceTalkFeedback(player)) {
            return;
        }
        FileConfiguration config = voiceConfig();
        sendVoiceBlockActionbar(player, config, "voice-chat-muted-talk");
        SoundUtil.play(player, config, "flagged");
    }

    /** Shorthand for voice packet block when sync-text-mute applies. */
    public void notifyVoiceBlocked(Player player) {
        notifyVoiceTalkBlocked(player);
    }

    /** Muted player tried to send a chat message. */
    public void notifyChatTypingBlocked(Player player) {
        if (player == null || !isChatMuted(player) || !tryAcquireChatTypingFeedback(player)) {
            return;
        }
        FileConfiguration config = voiceConfig();
        sendMutePunishFeedback(player);
        SoundUtil.play(player, config, "flagged");
        pauseIncomingChat(player);
    }

    /** Voice moderation applied a voice-only mute (fallback when apply-punish-mute is off). */
    public void notifyVoiceMuteApplied(Player player, String reason, long expiresAt) {
        if (player == null) {
            return;
        }
        FileConfiguration config = voiceConfig();
        String expires = expiresAt <= 0L
                ? "Permanent"
                : net.rarsmp.rarutils.punish.Punishment.formatDuration(
                Math.max(0, expiresAt - System.currentTimeMillis()));
        sendVoiceBlockChat(player, config, "voice-muted-applied",
                "{reason}", formatMuteReason(reason), "{expires}", expires);
        sendVoiceBlockActionbar(player, config, "voice-muted-applied",
                "{reason}", formatMuteReason(reason), "{expires}", expires);
        SoundUtil.play(player, config, "flagged");
        markVoiceTalkFeedback(player);
    }

    private boolean isVoiceOnlyMuted(Player player) {
        if (player == null || plugin.getVoiceChatIntegration() == null) {
            return false;
        }
        var moderation = plugin.getVoiceChatIntegration().moderationService();
        return moderation != null && moderation.isVoiceModMuted(player.getUniqueId());
    }

    /** Player was just muted via RarUtils punish system (text mute). */
    public void notifyMuteApplied(Player player, Punishment punishment) {
        if (player == null) {
            return;
        }
        FileConfiguration config = voiceConfig();
        if (punishment != null && plugin.getPunishMessageService() != null) {
            sendMutePunishChat(player, punishment);
            player.sendActionBar(buildMuteIssuedComponent(punishment));
        } else {
            sendVoiceBlockChat(player, config, "voice-muted-applied");
            sendVoiceBlockActionbar(player, config, "voice-muted-applied");
        }
        SoundUtil.play(player, config, "flagged");
        markVoiceTalkFeedback(player);
        pauseIncomingChat(player);
    }

    public void showVoiceBlockActionbar(Player player, FileConfiguration config, String messageKey,
                                        String... placeholders) {
        if (player == null || config == null) {
            return;
        }
        sendVoiceBlockActionbar(player, config, messageKey, placeholders);
    }

    public void showVoiceBlockChat(Player player, FileConfiguration config, String messageKey,
                                   String... placeholders) {
        if (player == null || config == null) {
            return;
        }
        sendVoiceBlockChat(player, config, messageKey, placeholders);
    }

    public void notifyVoiceBlockThrottled(Player player, FileConfiguration config, String messageKey,
                                          long cooldownMs, String... placeholders) {
        notifyVoiceBlockThrottled(player, config, messageKey, null, cooldownMs, placeholders);
    }

    public void notifyVoiceBlockThrottled(Player player, FileConfiguration config, String actionbarKey,
                                          String chatKey, long cooldownMs, String... placeholders) {
        if (player == null || config == null || actionbarKey == null || actionbarKey.isBlank()) {
            return;
        }
        long now = System.currentTimeMillis();
        UUID id = player.getUniqueId();
        Long last = lastVoiceTalkFeedbackAt.get(id);
        if (last != null && now - last < cooldownMs) {
            return;
        }
        lastVoiceTalkFeedbackAt.put(id, now);
        sendVoiceBlockActionbar(player, config, actionbarKey, placeholders);
        if (chatKey != null && !chatKey.isBlank()) {
            sendVoiceBlockChat(player, config, chatKey, placeholders);
        }
        SoundUtil.play(player, config, "flagged");
        pauseIncomingChat(player);
    }

    private void sendMutePunishFeedback(Player player) {
        sendMutePunishFeedback(player, getActiveChatMute(player));
    }

    private void sendMutePunishFeedback(Player player, Punishment mute) {
        if (player == null) {
            return;
        }
        FileConfiguration config = voiceConfig();
        // Typing in chat: the full reason + duration goes to CHAT; the action bar stays the
        // short "you are muted" line so the screen isn't cluttered.
        if (mute != null && plugin.getPunishMessageService() != null) {
            player.sendMessage(buildMuteIssuedComponent(mute));
            sendVoiceBlockActionbar(player, config, "voice-chat-muted-talk");
            return;
        }
        sendVoiceBlockChat(player, config, "voice-chat-muted-talk");
        sendVoiceBlockActionbar(player, config, "voice-chat-muted-talk");
    }

    private net.kyori.adventure.text.Component buildMuteIssuedComponent(Punishment mute) {
        String playerDuration = mute.isPermanent()
                ? plugin.getPunishMessageService().get("duration.permanent")
                : Punishment.formatDuration(Math.max(0, mute.getExpiresAt() - System.currentTimeMillis()));
        return plugin.getPunishMessageService().getComponent(
                "mute-issued-player",
                "reason", formatMuteReason(mute.getReason()),
                "duration", playerDuration,
                "id", mute.getId());
    }

    private void sendMutePunishChat(Player player) {
        sendMutePunishChat(player, getActiveChatMute(player));
    }

    private void sendMutePunishChat(Player player, Punishment mute) {
        if (player == null) {
            return;
        }
        if (mute != null && plugin.getPunishMessageService() != null) {
            player.sendMessage(buildMuteIssuedComponent(mute));
            return;
        }
        sendVoiceBlockChat(player, voiceConfig(), "voice-chat-muted-talk");
    }

    private boolean tryAcquireChatTypingFeedback(Player player) {
        return tryAcquireFeedback(player, lastChatTypingFeedbackAt);
    }

    private boolean tryAcquireVoiceTalkFeedback(Player player) {
        return tryAcquireFeedback(player, lastVoiceTalkFeedbackAt);
    }

    private boolean tryAcquireFeedback(Player player, Map<UUID, Long> lastFeedbackAt) {
        long now = System.currentTimeMillis();
        UUID id = player.getUniqueId();
        Long last = lastFeedbackAt.get(id);
        if (last != null && now - last < voiceFeedbackCooldownMs()) {
            return false;
        }
        lastFeedbackAt.put(id, now);
        return true;
    }

    private String formatMuteReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "Insults";
        }
        if (reason.equalsIgnoreCase("Voice insult") || reason.equalsIgnoreCase("Voice chat insult")) {
            return "Insults";
        }
        return reason;
    }

    private void pauseIncomingChat(Player player) {
        if (plugin.getChatPauseService() != null) {
            plugin.getChatPauseService().pause(player);
        }
    }

    private void sendVoiceBlockActionbar(Player player, FileConfiguration config, String messageKey,
                                         String... placeholders) {
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        if (section == null) {
            return;
        }
        String body = section.getString("message", "");
        if (body.isBlank()) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        String accent = config.getString("accent", "");
        if (accent != null && !accent.isBlank()) {
            body = body.replace("{accent}", accent);
        }
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String key = placeholders[i];
            if (!key.startsWith("{")) {
                key = "{" + key + "}";
            }
            body = body.replace(key, placeholders[i + 1]);
        }
        if (section.getBoolean("include-prefix", body.contains("{prefix}"))) {
            player.sendActionBar(TextUtil.parse(MessageUtil.format(prefix, body)));
        } else {
            player.sendActionBar(TextUtil.parse(body));
        }
    }

    private void sendVoiceBlockChat(Player player, FileConfiguration config, String messageKey,
                                    String... placeholders) {
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        if (section == null) {
            return;
        }
        String body = section.getString("message", "");
        if (body.isBlank()) {
            return;
        }
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        String accent = config.getString("accent", "");
        if (accent != null && !accent.isBlank()) {
            body = body.replace("{accent}", accent);
        }
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String key = placeholders[i];
            if (!key.startsWith("{")) {
                key = "{" + key + "}";
            }
            body = body.replace(key, placeholders[i + 1]);
        }
        if (section.getBoolean("include-prefix", body.contains("{prefix}"))) {
            player.sendMessage(TextUtil.parse(MessageUtil.format(prefix, body)));
        } else {
            player.sendMessage(TextUtil.parse(body));
        }
    }

    private FileConfiguration voiceConfig() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        if (config != null) {
            return config;
        }
        return plugin.getPunishMessageService().getConfig();
    }

    public long voiceFeedbackCooldownMs() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        if (config == null) {
            return 30_000L;
        }
        return Math.max(1000L, config.getLong("punish-sync.voice-feedback-cooldown-ms", 30_000L));
    }

    public void markVoiceTalkFeedback(Player player) {
        if (player != null) {
            lastVoiceTalkFeedbackAt.put(player.getUniqueId(), System.currentTimeMillis());
        }
    }

    public void clearPlayer(UUID playerId) {
        lastChatTypingFeedbackAt.remove(playerId);
        lastVoiceTalkFeedbackAt.remove(playerId);
    }
}
