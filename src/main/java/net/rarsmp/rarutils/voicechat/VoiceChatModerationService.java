package net.rarsmp.rarutils.voicechat;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class VoiceChatModerationService implements Listener {

    private final RarUtils plugin;
    private final VoiceChatModerationClient client;
    private final Map<UUID, VoiceChatAudioBuffer> buffers = new ConcurrentHashMap<>();
    private final Map<UUID, Long> voiceMutedUntil = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastAnalyzeAt = new ConcurrentHashMap<>();
    private final Map<UUID, String> muteReasons = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> insultStrikes = new ConcurrentHashMap<>();
    private final Map<UUID, Long> insultStrikeExpiry = new ConcurrentHashMap<>();
    private final Set<UUID> insultWarnShown = ConcurrentHashMap.newKeySet();
    private volatile de.maxhenkel.voicechat.api.VoicechatServerApi voiceApi;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public VoiceChatModerationService(RarUtils plugin) {
        this.plugin = plugin;
        this.client = new VoiceChatModerationClient(plugin);
    }

    public void bindApi(de.maxhenkel.voicechat.api.VoicechatServerApi api) {
        this.voiceApi = api;
        plugin.getLogger().info("Simple Voice Chat moderation API connected.");
    }

    public de.maxhenkel.voicechat.api.VoicechatServerApi voiceApi() {
        return voiceApi;
    }

    public void applyVoiceTosConnectionState(org.bukkit.entity.Player player, boolean allowed) {
        if (player == null || voiceApi == null) {
            return;
        }
        de.maxhenkel.voicechat.api.VoicechatConnection connection = voiceApi.getConnectionOf(player.getUniqueId());
        if (connection == null) {
            return;
        }
        connection.setConnected(allowed);
        connection.setDisabled(!allowed);
    }

    public boolean enabled() {
        return plugin.getFeatureManager().isEnabled("voice-moderation")
                && plugin.getVoiceModerationConfig().getBoolean("enabled", true);
    }

    public boolean shouldBlockVoice(Player player) {
        if (player == null) {
            return false;
        }
        if (plugin.getVoiceTosService() != null && plugin.getVoiceTosService().mustAcceptBeforeVoice(player)) {
            return true;
        }
        if (bypassesVoiceFilter(player)) {
            return false;
        }
        UUID id = player.getUniqueId();
        Long until = voiceMutedUntil.get(id);
        if (until != null) {
            if (until <= 0L || until > System.currentTimeMillis()) {
                return true;
            }
            voiceMutedUntil.remove(id);
            muteReasons.remove(id);
        }
        if (plugin.getVoiceModerationConfig().getBoolean("sync-text-mute", true)
                && plugin.getPunishmentManager() != null
                && plugin.getPunishmentManager().isMuted(id)) {
            return true;
        }
        return false;
    }

    /** Called when a mic packet is cancelled (chat mute or voice moderation mute). */
    public void onVoicePacketBlocked(Player player) {
        if (player == null) {
            return;
        }
        if (plugin.getVoiceTosService() != null && plugin.getVoiceTosService().mustAcceptBeforeVoice(player)) {
            plugin.getVoiceTosService().notifyVoiceBlocked(player);
            return;
        }
        if (plugin.getMuteEnforcementService() != null
                && plugin.getMuteEnforcementService().isChatMuted(player)) {
            plugin.getMuteEnforcementService().notifyVoiceBlocked(player);
            return;
        }
        if (isVoiceModMuted(player.getUniqueId()) && plugin.getMuteEnforcementService() != null) {
            plugin.getMuteEnforcementService().notifyVoiceTalkBlocked(player);
        }
    }

    public boolean isVoiceModMuted(UUID playerId) {
        Long until = voiceMutedUntil.get(playerId);
        return until != null && (until <= 0L || until > System.currentTimeMillis());
    }

    public void ingestAudio(Player player, short[] pcm) {
        if (!enabled() || player == null || pcm == null || pcm.length == 0) {
            return;
        }
        UUID id = player.getUniqueId();
        VoiceChatAudioBuffer buffer = buffers.computeIfAbsent(id, ignored -> new VoiceChatAudioBuffer());
        buffer.append(pcm);

        FileConfiguration config = plugin.getVoiceModerationConfig();
        long now = System.currentTimeMillis();
        long cooldown = Math.max(1000L, config.getLong("analyze-cooldown-ms", 2500L));
        Long last = lastAnalyzeAt.get(id);
        if (last != null && now - last < cooldown) {
            return;
        }

        int minAudioMs = Math.max(200, config.getInt("min-audio-ms", 800));
        int bufferMs = Math.max(1000, config.getInt("buffer-ms", 3000));
        short[] chunk = buffer.drainIfReady(minAudioMs, bufferMs, now);
        if (chunk == null) {
            return;
        }
        lastAnalyzeAt.put(id, now);

        byte[] wav = WavUtil.toWav(chunk);
        if (wav.length == 0) {
            return;
        }
        byte[] wavCopy = wav.clone();
        String playerName = player.getName();
        client.analyze(id, playerName, wavCopy).thenAccept(result ->
                Bukkit.getScheduler().runTask(plugin, () -> handleResult(player, result, wavCopy)));
    }

    private void handleResult(Player player, VoiceModerationResult result, byte[] wav) {
        if (player == null || !player.isOnline() || result == null) {
            return;
        }
        String transcript = result.transcript() == null ? "" : result.transcript().trim();

        if (!transcript.isBlank() && insultFilterEnabled()) {
            if (processInsultStrike(player, transcript, wav)) {
                return;
            }
        }

        if (result.allowed()) {
            return;
        }
        String reason = result.reason().isBlank() ? "Voice violation" : result.reason();
        int duration = plugin.getVoiceModerationConfig().getInt("actions.voice-mute-duration-seconds", 300);
        VoicePunishmentLog log = muteVoice(player, reason, System.currentTimeMillis() + duration * 1000L);
        notifyStaffAndDiscord(player, result, wav, log, null);
    }

    private long resolveVoiceInsultExpiresAt(UUID playerId) {
        if (plugin.getPunishmentEscalationService() != null) {
            return plugin.getPunishmentEscalationService().resolveVoiceInsultExpiresAt(playerId);
        }
        return System.currentTimeMillis() + 3600_000L;
    }

    private long resolveVoiceSlurExpiresAt(UUID playerId) {
        if (plugin.getPunishmentEscalationService() != null) {
            return plugin.getPunishmentEscalationService().resolveVoiceInsultExpiresAt(playerId);
        }
        return System.currentTimeMillis() + 86_400_000L;
    }

    private boolean bypassesVoiceFilter(Player player) {
        return plugin.getAdminSettingsService() != null
                && plugin.getAdminSettingsService().bypassesVoiceFilter(player);
    }

    private boolean insultFilterEnabled() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        if (!config.getBoolean("insult-filter.enabled", true)) {
            return false;
        }
        if (!config.getBoolean("insult-filter.use-chat-filter-words", true)) {
            return false;
        }
        return plugin.getChatFilterService() != null;
    }

    /** @return true if insult was detected (warn or mute handled) */
    private boolean processInsultStrike(Player player, String transcript, byte[] wav) {
        if (bypassesVoiceFilter(player)) {
            return false;
        }
        ChatFilterService chatFilter = plugin.getChatFilterService();
        if (chatFilter == null) {
            return false;
        }
        Optional<String> blocked = chatFilter.findBlockedWord(transcript);
        if (blocked.isEmpty()) {
            return false;
        }

        FileConfiguration config = plugin.getVoiceModerationConfig();
        UUID id = player.getUniqueId();
        String matchedWord = blocked.get();
        boolean slur = isSlurWord(matchedWord);

        if (slur && config.getBoolean("insult-filter.instant-mute-slurs", true)) {
            insultStrikes.remove(id);
            insultStrikeExpiry.remove(id);
            insultWarnShown.remove(id);
            String reason = config.getString("insult-filter.slur-mute-reason", "Slurs");
            if (reason == null || reason.isBlank()) {
                reason = "Slurs";
            }
            VoicePunishmentLog log = muteVoice(player, reason, resolveVoiceSlurExpiresAt(id));
            logVoicePunishment(player, log, transcript, matchedWord, wav);
            flagVoiceSus(player, "Voice mute: Slurs", transcript);
            return true;
        }

        long now = System.currentTimeMillis();
        long resetMs = Math.max(60_000L, config.getLong("insult-filter.strike-reset-seconds", 600) * 1000L);
        Long expiry = insultStrikeExpiry.get(id);
        if (expiry != null && now > expiry) {
            insultStrikes.remove(id);
            insultStrikeExpiry.remove(id);
            insultWarnShown.remove(id);
        }

        int strikes = insultStrikes.merge(id, 1, Integer::sum);
        insultStrikeExpiry.put(id, now + resetMs);
        int threshold = Math.max(1, config.getInt("insult-filter.strikes-before-mute", 2));

        if (strikes >= threshold) {
            insultStrikes.remove(id);
            insultStrikeExpiry.remove(id);
            insultWarnShown.remove(id);
            String reason = config.getString("insult-filter.mute-reason", "Insults");
            if (reason == null || reason.isBlank()) {
                reason = "Insults";
            }
            VoicePunishmentLog log = muteVoice(player, reason, resolveVoiceInsultExpiresAt(id));
            logVoicePunishment(player, log, transcript, matchedWord, wav);
            flagVoiceSus(player, "Voice mute: Insults", transcript);
            return true;
        }

        if (config.getBoolean("insult-filter.warn-player", true) && !insultWarnShown.contains(id)) {
            insultWarnShown.add(id);
            if (plugin.getMuteEnforcementService() != null) {
                plugin.getMuteEnforcementService().showVoiceBlockActionbar(player, config, "insult-warn");
            }
            SoundUtil.play(player, config, "flagged");
        }
        return true;
    }

    private boolean isSlurWord(String word) {
        if (word == null || word.isBlank()) {
            return false;
        }
        List<String> slurs = plugin.getVoiceModerationConfig().getStringList("insult-filter.slur-words");
        String normalized = word.toLowerCase(Locale.ROOT);
        for (String slur : slurs) {
            if (slur != null && !slur.isBlank() && slur.toLowerCase(Locale.ROOT).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private void flagVoiceSus(Player player, String reason, String transcript) {
        if (!plugin.getVoiceModerationConfig().getBoolean("actions.flag-sus", true)
                || plugin.getSuspicionService() == null) {
            return;
        }
        String detail = transcript == null || transcript.isBlank()
                ? reason
                : reason + " — " + truncate(transcript, 80);
        plugin.getSuspicionService().flagSilent(player, detail);
    }

    private void logVoicePunishment(Player player, VoicePunishmentLog log, String transcript,
                                    String matchedWord, byte[] wav) {
        if (log == null || plugin.getGoliathService() == null) {
            return;
        }
        plugin.getGoliathService().onVoicePunishmentIssued(log, transcript, matchedWord, wav);
    }

    public VoicePunishmentLog muteVoice(Player player, String reason, long expiresAt) {
        if (player == null) {
            return null;
        }
        UUID id = player.getUniqueId();
        FileConfiguration config = plugin.getVoiceModerationConfig();

        if (config.getBoolean("actions.apply-punish-mute", false)
                && plugin.getPunishmentManager() != null) {
            UUID staffUuid = UUID.fromString("00000000-0000-0000-0000-000000000000");
            Punishment punishment = plugin.getPunishmentManager().issue(
                    id, player.getName(), PunishType.MUTE, reason, staffUuid, "Voice Moderation", expiresAt);
            if (plugin.getMuteEnforcementService() != null) {
                plugin.getMuteEnforcementService().notifyMuteApplied(player, punishment);
            }
            voiceMutedUntil.remove(id);
            muteReasons.remove(id);
            return toVoiceLog(punishment);
        }

        voiceMutedUntil.put(id, expiresAt <= 0 ? -1L : expiresAt);
        muteReasons.put(id, reason);
        VoicePunishmentLog log = new VoicePunishmentLog(
                "V" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x100000, 0xFFFFFF)),
                id,
                player.getName(),
                reason,
                "Voice Moderation",
                System.currentTimeMillis(),
                expiresAt <= 0 ? -1L : expiresAt);
        if (config.getBoolean("actions.notify-player", true) && plugin.getMuteEnforcementService() != null) {
            plugin.getMuteEnforcementService().notifyVoiceMuteApplied(player, reason, expiresAt);
        }
        return log;
    }

    private static VoicePunishmentLog toVoiceLog(Punishment punishment) {
        if (punishment == null) {
            return null;
        }
        return new VoicePunishmentLog(
                punishment.getId(),
                punishment.getPlayerUuid(),
                punishment.getPlayerName(),
                punishment.getReason(),
                punishment.getStaffName(),
                punishment.getIssuedAt(),
                punishment.isPermanent() ? -1L : punishment.getExpiresAt());
    }

    public void muteVoice(Player player, String reason, int durationSeconds) {
        long expiresAt = durationSeconds <= 0
                ? -1L
                : System.currentTimeMillis() + durationSeconds * 1000L;
        muteVoice(player, reason, expiresAt);
    }

    private void notifyStaffAndDiscord(Player player, VoiceModerationResult result, byte[] wav,
                                       VoicePunishmentLog log, String matchedWord) {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        String reason = result.reason().isBlank() ? "Voice violation" : result.reason();
        if (config.getBoolean("actions.notify-staff", true)) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!online.hasPermission("rarutils.voicemod.notify")) {
                    continue;
                }
                if (plugin.getStaffSettingsService() != null
                        && !plugin.getStaffSettingsService().wantsAlert(online, "voice-mod-alerts")) {
                    continue;
                }
                MessageUtil.sendFeature(online, config, "staff-flagged",
                        "{player}", player.getName(), "{reason}", reason);
            }
        }
        flagVoiceSus(player, "Voice mute: " + reason, result.transcript());
        if (log != null) {
            String transcript = result.transcript() == null ? "" : result.transcript().trim();
            logVoicePunishment(player, log, transcript, matchedWord, wav);
        } else {
            postLegacyDiscordWebhook(player, reason, result.transcript());
        }
    }

    public void unmuteVoice(Player player) {
        if (player == null) {
            return;
        }
        voiceMutedUntil.remove(player.getUniqueId());
        muteReasons.remove(player.getUniqueId());
        MessageUtil.sendFeature(player, plugin.getVoiceModerationConfig(), "voice-unmuted");
    }

    public void clearPlayer(UUID playerId) {
        buffers.remove(playerId);
        lastAnalyzeAt.remove(playerId);
        insultStrikes.remove(playerId);
        insultStrikeExpiry.remove(playerId);
        insultWarnShown.remove(playerId);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        clearPlayer(playerId);
        if (plugin.getMuteEnforcementService() != null) {
            plugin.getMuteEnforcementService().clearPlayer(playerId);
        }
    }

    private void postLegacyDiscordWebhook(Player player, String reason, String transcript) {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        if (config.getBoolean("discord.use-goliath", true)) {
            return;
        }
        if (!config.getBoolean("discord.enabled", false)) {
            return;
        }
        String webhook = config.getString("discord.webhook-url", "").trim();
        if (webhook.isBlank()) {
            return;
        }
        StringBuilder description = new StringBuilder();
        description.append("**Player:** ").append(player.getName()).append("\n");
        description.append("**Reason:** ").append(reason).append("\n");
        if (config.getBoolean("discord.include-transcript", true) && transcript != null && !transcript.isBlank()) {
            description.append("**Transcript:** ").append(truncate(transcript, 900));
        }
        String json = "{\"embeds\":[{\"title\":\"Voice moderation flag\",\"description\":"
                + jsonString(description.toString()) + ",\"color\":16711680}]}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(webhook))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .exceptionally(ex -> null);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "\"\"";
        }
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "") + "\"";
    }
}
