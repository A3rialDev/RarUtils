package net.rarsmp.rarutils.voicechat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class VoiceChatModerationClient {

    private static final long EXTERNAL_API_BACKOFF_MS = 300_000L;

    private final RarUtils plugin;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private volatile long externalApiBackoffUntil;
    private volatile boolean externalApiBackoffLogged;

    public VoiceChatModerationClient(RarUtils plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<VoiceModerationResult> analyze(UUID playerId, String playerName, byte[] wavBytes) {
        if (wavBytes == null || wavBytes.length == 0) {
            return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
        }
        FileConfiguration config = plugin.getVoiceModerationConfig();
        String provider = config.getString("provider", "external").toLowerCase(Locale.ROOT);
        if ("openai".equals(provider)) {
            return analyzeOpenAi(playerId, playerName, wavBytes, config);
        }
        if ("whisper-only".equals(provider) || "openai-whisper-only".equals(provider)) {
            return transcribeOpenAiOnly(playerName, wavBytes, config);
        }
        return analyzeExternal(playerId, playerName, wavBytes, config);
    }

    /** Transcribe only — always allowed; RarUtils insult-filter handles swear strikes locally. */
    private CompletableFuture<VoiceModerationResult> transcribeOpenAiOnly(String playerName,
                                                                          byte[] wavBytes,
                                                                          FileConfiguration config) {
        String apiKey = config.getString("openai.api-key", "").trim();
        if (apiKey.isBlank()) {
            plugin.getLogger().warning("Voice provider=whisper-only but openai.api-key is empty");
            return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
        }
        String boundary = "----RarUtilsVoice" + System.currentTimeMillis();
        byte[] multipart = buildWhisperMultipart(boundary, playerName + ".wav", wavBytes, config);
        HttpRequest whisperRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/audio/transcriptions"))
                .timeout(Duration.ofSeconds(45))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(multipart))
                .build();
        return httpClient.sendAsync(whisperRequest, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() >= 400) {
                        plugin.getLogger().warning("OpenAI Whisper failed: HTTP " + response.statusCode());
                        return VoiceModerationResult.allowed("");
                    }
                    return VoiceModerationResult.allowed(parseWhisperTranscript(response.body()));
                })
                .exceptionally(ex -> {
                    plugin.getLogger().warning("OpenAI whisper-only error: " + ex.getMessage());
                    return VoiceModerationResult.allowed("");
                });
    }

    private CompletableFuture<VoiceModerationResult> analyzeExternal(UUID playerId, String playerName,
                                                                     byte[] wavBytes, FileConfiguration config) {
        String url = config.getString("external.url", "").trim();
        if (url.isBlank()) {
            return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
        }
        long now = System.currentTimeMillis();
        if (now < externalApiBackoffUntil) {
            return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
        }
        JsonObject body = new JsonObject();
        body.addProperty("playerUuid", playerId.toString());
        body.addProperty("playerName", playerName);
        body.addProperty("audioFormat", "wav");
        body.addProperty("sampleRate", WavUtil.sampleRate());
        body.addProperty("audioBase64", Base64.getEncoder().encodeToString(wavBytes));

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofMillis(Math.max(5000, config.getLong("external.read-timeout-ms", 30000L))))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
        String auth = config.getString("external.authorization", "").trim();
        if (!auth.isBlank()) {
            builder.header("Authorization", auth);
        }
        return httpClient.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    clearExternalApiBackoff();
                    return parseExternalResponse(response.body());
                })
                .exceptionally(ex -> {
                    markExternalApiUnavailable(url, ex);
                    return VoiceModerationResult.allowed("");
                });
    }

    private void markExternalApiUnavailable(String url, Throwable ex) {
        externalApiBackoffUntil = System.currentTimeMillis() + EXTERNAL_API_BACKOFF_MS;
        if (externalApiBackoffLogged) {
            return;
        }
        externalApiBackoffLogged = true;
        plugin.getLogger().warning("Voice moderation external API unreachable at " + url + ": "
                + ex.getMessage() + ". Skipping voice analysis for "
                + (EXTERNAL_API_BACKOFF_MS / 60_000L) + " minutes. "
                + "In Docker use the host gateway URL (see voice-moderation.yml), "
                + "or switch provider to whisper-only/openai.");
    }

    private void clearExternalApiBackoff() {
        if (externalApiBackoffUntil > 0L || externalApiBackoffLogged) {
            if (externalApiBackoffLogged) {
                plugin.getLogger().info("Voice moderation external API is reachable again.");
            }
            externalApiBackoffUntil = 0L;
            externalApiBackoffLogged = false;
        }
    }

    private VoiceModerationResult parseExternalResponse(String body) {
        if (body == null || body.isBlank()) {
            return VoiceModerationResult.allowed("");
        }
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            boolean allowed = !json.has("allowed") || json.get("allowed").getAsBoolean();
            String transcript = json.has("transcript") ? json.get("transcript").getAsString() : "";
            String reason = json.has("reason") ? json.get("reason").getAsString() : "Voice violation";
            String severity = json.has("severity") ? json.get("severity").getAsString() : "high";
            if (allowed) {
                return VoiceModerationResult.allowed(transcript);
            }
            return VoiceModerationResult.blocked(transcript, reason, severity);
        } catch (Exception ex) {
            plugin.getLogger().warning("Voice moderation external API returned invalid JSON");
            return VoiceModerationResult.allowed("");
        }
    }

    private CompletableFuture<VoiceModerationResult> analyzeOpenAi(UUID playerId, String playerName,
                                                                   byte[] wavBytes, FileConfiguration config) {
        String apiKey = config.getString("openai.api-key", "").trim();
        if (apiKey.isBlank()) {
            plugin.getLogger().warning("Voice moderation provider=openai but openai.api-key is empty");
            return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
        }
        String boundary = "----RarUtilsVoice" + System.currentTimeMillis();
        byte[] multipart = buildWhisperMultipart(boundary, playerName + ".wav", wavBytes, config);
        HttpRequest whisperRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/audio/transcriptions"))
                .timeout(Duration.ofSeconds(45))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(multipart))
                .build();

        return httpClient.sendAsync(whisperRequest, HttpResponse.BodyHandlers.ofString())
                .thenCompose(response -> {
                    if (response.statusCode() >= 400) {
                        plugin.getLogger().warning("OpenAI Whisper failed: HTTP " + response.statusCode());
                        return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
                    }
                    String transcript = parseWhisperTranscript(response.body());
                    if (transcript.isBlank()) {
                        return CompletableFuture.completedFuture(VoiceModerationResult.allowed(""));
                    }
                    return moderateOpenAiText(apiKey, transcript, config);
                })
                .exceptionally(ex -> {
                    plugin.getLogger().warning("OpenAI voice moderation error: " + ex.getMessage());
                    return VoiceModerationResult.allowed("");
                });
    }

    private CompletableFuture<VoiceModerationResult> moderateOpenAiText(String apiKey, String transcript,
                                                                        FileConfiguration config) {
        JsonObject body = new JsonObject();
        body.addProperty("model", config.getString("openai.moderation-model", "omni-moderation-latest"));
        body.addProperty("input", transcript);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/moderations"))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() >= 400) {
                        return VoiceModerationResult.allowed(transcript);
                    }
                    return parseOpenAiModeration(transcript, response.body());
                });
    }

    private VoiceModerationResult parseOpenAiModeration(String transcript, String body) {
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            var results = json.getAsJsonArray("results");
            if (results == null || results.isEmpty()) {
                return VoiceModerationResult.allowed(transcript);
            }
            JsonObject first = results.get(0).getAsJsonObject();
            boolean flagged = first.has("flagged") && first.get("flagged").getAsBoolean();
            if (!flagged) {
                return VoiceModerationResult.allowed(transcript);
            }
            String reason = "Inappropriate language";
            if (first.has("categories")) {
                JsonObject categories = first.getAsJsonObject("categories");
                for (String key : categories.keySet()) {
                    if (categories.get(key).getAsBoolean()) {
                        reason = key.replace('_', ' ');
                        break;
                    }
                }
            }
            return VoiceModerationResult.blocked(transcript, reason, "high");
        } catch (Exception ex) {
            return VoiceModerationResult.allowed(transcript);
        }
    }

    private static String parseWhisperTranscript(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            return json.has("text") ? json.get("text").getAsString().trim() : "";
        } catch (Exception ex) {
            return "";
        }
    }

    private static byte[] buildWhisperMultipart(String boundary, String filename, byte[] wavBytes,
                                                  FileConfiguration config) {
        String language = config.getString("openai.language", "en");
        String model = config.getString("openai.whisper-model", "whisper-1");
        String preamble = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"model\"\r\n\r\n"
                + model + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"language\"\r\n\r\n"
                + language + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n";
        String closing = "\r\n--" + boundary + "--\r\n";
        byte[] pre = preamble.getBytes(StandardCharsets.UTF_8);
        byte[] close = closing.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[pre.length + wavBytes.length + close.length];
        System.arraycopy(pre, 0, out, 0, pre.length);
        System.arraycopy(wavBytes, 0, out, pre.length, wavBytes.length);
        System.arraycopy(close, 0, out, pre.length + wavBytes.length, close.length);
        return out;
    }
}
