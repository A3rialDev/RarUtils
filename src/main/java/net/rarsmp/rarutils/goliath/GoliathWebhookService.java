package net.rarsmp.rarutils.goliath;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.discord.DiscordTextUtil;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.voicechat.VoicePunishmentLog;
import net.rarsmp.rarutils.voicechat.WavUtil;
import org.bukkit.configuration.file.FileConfiguration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

public final class GoliathWebhookService {

    private final RarUtils plugin;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public GoliathWebhookService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void postBan(Punishment punishment) {
        postPunishment(punishment);
    }

    public void postPunishment(Punishment punishment) {
        if (!shouldPostPunishments()) {
            return;
        }
        String expiresLabel = punishment.isPermanent()
                ? "Permanent"
                : punishment.getFormattedExpiresAt();
        String body = "{" +
                GoliathJson.string("type", punishment.getType().name()) + "," +
                GoliathJson.string("id", punishment.getId()) + "," +
                GoliathJson.string("playerUuid", punishment.getPlayerUuid().toString()) + "," +
                GoliathJson.string("playerName", DiscordTextUtil.stripForDiscord(punishment.getPlayerName())) + "," +
                GoliathJson.string("staffName", DiscordTextUtil.stripForDiscord(punishment.getStaffName())) + "," +
                GoliathJson.string("reason", DiscordTextUtil.stripForDiscord(punishment.getReason())) + "," +
                GoliathJson.bool("permanent", punishment.isPermanent()) + "," +
                GoliathJson.string("expiresAtLabel", DiscordTextUtil.stripForDiscord(expiresLabel)) + "," +
                GoliathJson.string("durationLabel", DiscordTextUtil.formatDuration(punishment)) + "," +
                GoliathJson.number("issuedAt", punishment.getIssuedAt()) +
                "}";
        postAsync("/internal/punishment", body);
    }

    public void postVoicePunishment(VoicePunishmentLog log, String transcript, String matchedWord, byte[] wavBytes) {
        if (!shouldPostVoicePunishments() || log == null) {
            return;
        }
        String expiresLabel = log.isPermanent() ? "Permanent" : log.expiresLabel();
        StringBuilder body = new StringBuilder();
        body.append("{");
        body.append(GoliathJson.string("type", "VOICE_MUTE")).append(",");
        body.append(GoliathJson.string("id", log.id())).append(",");
        body.append(GoliathJson.string("playerUuid", log.playerUuid().toString())).append(",");
        body.append(GoliathJson.string("playerName", log.playerName())).append(",");
        body.append(GoliathJson.string("staffName", log.staffName())).append(",");
        body.append(GoliathJson.string("reason", log.reason())).append(",");
        body.append(GoliathJson.bool("permanent", log.isPermanent())).append(",");
        body.append(GoliathJson.string("expiresAtLabel", expiresLabel)).append(",");
        body.append(GoliathJson.number("issuedAt", log.issuedAt() / 1000L)).append(",");
        body.append(GoliathJson.bool("voicePunishment", true));
        if (matchedWord != null && !matchedWord.isBlank()) {
            body.append(",").append(GoliathJson.string("matchedWord", matchedWord));
        }
        FileConfiguration voiceConfig = plugin.getVoiceModerationConfig();
        if (voiceConfig.getBoolean("discord.include-transcript", true)
                && transcript != null && !transcript.isBlank()) {
            body.append(",").append(GoliathJson.string("transcript", truncate(transcript, 900)));
        }
        if (voiceConfig.getBoolean("discord.include-audio", true)
                && wavBytes != null && wavBytes.length > 0) {
            byte[] capped = capWavForUpload(wavBytes, voiceConfig.getInt("discord.max-audio-bytes", 150_000));
            if (capped.length > 0) {
                body.append(",").append(GoliathJson.string("audioBase64",
                        Base64.getEncoder().encodeToString(capped)));
                body.append(",").append(GoliathJson.string("audioFormat", "wav"));
            }
        }
        body.append("}");
        postAsyncWithTimeout("/internal/voice-punishment", body.toString(), 30);
    }

    /** @deprecated voice-only mutes use {@link VoicePunishmentLog} */
    public void postVoicePunishment(Punishment punishment, String transcript, String matchedWord, byte[] wavBytes) {
        if (punishment == null) {
            return;
        }
        VoicePunishmentLog log = new VoicePunishmentLog(
                punishment.getId(),
                punishment.getPlayerUuid(),
                punishment.getPlayerName(),
                punishment.getReason(),
                punishment.getStaffName(),
                punishment.getIssuedAt(),
                punishment.isPermanent() ? -1L : punishment.getExpiresAt());
        postVoicePunishment(log, transcript, matchedWord, wavBytes);
    }

    private static byte[] capWavForUpload(byte[] wavBytes, int maxBytes) {
        if (wavBytes == null || wavBytes.length == 0) {
            return new byte[0];
        }
        if (wavBytes.length <= maxBytes) {
            return wavBytes;
        }
        // WAV header is 44 bytes; trim PCM data to fit under maxBytes
        int maxPcmBytes = Math.max(0, maxBytes - 44);
        int maxSamples = maxPcmBytes / 2;
        if (maxSamples <= 0 || wavBytes.length <= 44) {
            return new byte[0];
        }
        int pcmSamples = (wavBytes.length - 44) / 2;
        short[] pcm = new short[Math.min(pcmSamples, maxSamples)];
        java.nio.ByteBuffer buf = java.nio.ByteBuffer.wrap(wavBytes, 44, pcm.length * 2)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = buf.getShort();
        }
        return WavUtil.toWav(pcm);
    }

    private boolean shouldPostVoicePunishments() {
        FileConfiguration voiceConfig = plugin.getVoiceModerationConfig();
        if (!voiceConfig.getBoolean("discord.enabled", false)) {
            return false;
        }
        if (!voiceConfig.getBoolean("discord.use-goliath", true)) {
            return false;
        }
        return shouldPostPunishments();
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }

    public void postChatViolation(net.rarsmp.rarutils.chatfilter.ChatViolation violation) {
        if (!shouldPostChatViolations()) {
            return;
        }
        String message = violation.message();
        if (message.length() > 900) {
            message = message.substring(0, 900) + "...";
        }
        String body = "{" +
                GoliathJson.number("id", violation.id()) + "," +
                GoliathJson.string("playerUuid", violation.playerUuid().toString()) + "," +
                GoliathJson.string("playerName", violation.playerName()) + "," +
                GoliathJson.string("word", violation.word()) + "," +
                GoliathJson.string("message", message) + "," +
                GoliathJson.number("timestamp", violation.timestamp()) +
                "}";
        postAsync("/internal/chat-violation", body);
    }

    public void postReplay(DuelReplay replay, String wagerLabel) {
        if (!shouldPostReplays()) {
            return;
        }
        String body = "{" +
                GoliathJson.string("id", replay.id()) + "," +
                GoliathJson.string("winnerUuid", replay.winnerUuid().toString()) + "," +
                GoliathJson.string("winnerName", replay.winnerName()) + "," +
                GoliathJson.string("loserUuid", replay.loserUuid().toString()) + "," +
                GoliathJson.string("loserName", replay.loserName()) + "," +
                GoliathJson.number("wager", replay.wager()) + "," +
                GoliathJson.string("wagerLabel", wagerLabel) + "," +
                GoliathJson.bool("forfeit", replay.forfeit()) + "," +
                GoliathJson.number("finishedAt", replay.finishedAt()) + "," +
                GoliathJson.string("viewCommand", "/matchreplay " + replay.id()) +
                "}";
        postAsync("/internal/replay", body);
    }

    public void syncToken(ApiToken token) {
        if (!enabled()) {
            return;
        }
        boolean logDiscord = plugin.getGoliathConfig().getBoolean("discord-logs.tokens", false);
        String body = "{" +
                GoliathJson.string("token", token.token()) + "," +
                GoliathJson.string("playerUuid", token.playerUuid().toString()) + "," +
                GoliathJson.string("playerName", token.playerName()) + "," +
                GoliathJson.string("colorHex", token.colorHex()) + "," +
                GoliathJson.number("createdAt", token.createdAt()) + "," +
                GoliathJson.bool("logDiscord", logDiscord) +
                "}";
        postAsync("/internal/token", body);
    }

    private boolean shouldPostPunishments() {
        return enabled() && plugin.getGoliathConfig().getBoolean("discord-logging.punishments.enabled",
                plugin.getGoliathConfig().getBoolean("discord-logs.bans", true));
    }

    private boolean shouldPostChatViolations() {
        return enabled() && plugin.getGoliathConfig().getBoolean("discord-logging.chat-violations.enabled", true);
    }

    @SuppressWarnings("unused")
    private boolean shouldPostBans() {
        return shouldPostPunishments();
    }

    private boolean shouldPostReplays() {
        return enabled() && plugin.getGoliathConfig().getBoolean("discord-logs.replays", true);
    }

    private boolean enabled() {
        return plugin.getGoliathConfig().getBoolean("enabled", true);
    }

    private void postAsync(String path, String jsonBody) {
        postAsyncWithTimeout(path, jsonBody, 8);
    }

    private void postAsyncWithTimeout(String path, String jsonBody, int timeoutSeconds) {
        FileConfiguration config = plugin.getGoliathConfig();
        String baseUrl = config.getString("webhook.base-url", "").trim();
        if (baseUrl.isEmpty()) {
            return;
        }
        String secret = config.getString("webhook.shared-secret", "");
        plugin.getAsyncExecutor().runAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl.replaceAll("/$", "") + path))
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .header("Content-Type", "application/json")
                        .header("X-Goliath-Secret", secret)
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() >= 300) {
                    plugin.getLogger().warning("Goliath webhook " + path + " failed: HTTP " + response.statusCode());
                }
            } catch (Exception ex) {
                plugin.getLogger().warning("Goliath webhook " + path + " error: " + ex.getMessage());
            }
        });
    }
}
