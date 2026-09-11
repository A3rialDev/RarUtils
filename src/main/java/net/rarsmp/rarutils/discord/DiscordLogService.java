package net.rarsmp.rarutils.discord;



import net.rarsmp.rarutils.RarUtils;

import net.rarsmp.rarutils.chatfilter.ChatViolation;

import net.rarsmp.rarutils.goliath.GoliathJson;

import net.rarsmp.rarutils.goliath.GoliathWebhookService;

import net.rarsmp.rarutils.punish.Punishment;

import net.rarsmp.rarutils.punish.PunishType;

import org.bukkit.configuration.file.FileConfiguration;



import java.net.URI;

import java.net.http.HttpClient;

import java.net.http.HttpRequest;

import java.net.http.HttpResponse;

import java.time.Duration;

import java.time.Instant;

import java.util.Locale;



public final class DiscordLogService {



    private final RarUtils plugin;

    private final GoliathWebhookService goliathWebhook;

    private final HttpClient client = HttpClient.newBuilder()

            .connectTimeout(Duration.ofSeconds(5))

            .build();



    public DiscordLogService(RarUtils plugin, GoliathWebhookService goliathWebhook) {

        this.plugin = plugin;

        this.goliathWebhook = goliathWebhook;

    }



    public void logPunishment(Punishment punishment) {

        if (!punishmentsEnabled() || !typeEnabled(punishment.getType())) {

            return;

        }

        if (isVoiceModerationPunishment(punishment)) {

            return;

        }

        String mode = deliveryMode();

        if (usesWebhook(mode)) {

            postWebhook(buildPunishmentPayload(punishment));

        }

        if (usesBot(mode) && goliathWebhook != null) {

            goliathWebhook.postPunishment(punishment);

        }

    }



    public void logChatViolation(ChatViolation violation) {

        if (!chatViolationsEnabled()) {

            return;

        }

        String mode = deliveryMode();

        if (usesWebhook(mode)) {

            postWebhook(buildChatViolationPayload(violation));

        }

        if (usesBot(mode) && goliathWebhook != null) {

            goliathWebhook.postChatViolation(violation);

        }

    }



    private static boolean isVoiceModerationPunishment(Punishment punishment) {

        return "Voice Moderation".equalsIgnoreCase(punishment.getStaffName());

    }



    private boolean punishmentsEnabled() {

        FileConfiguration config = plugin.getGoliathConfig();

        if (!config.getBoolean("discord-logging.enabled", true)) {

            return false;

        }

        return config.getBoolean("discord-logging.punishments.enabled",

                config.getBoolean("discord-logs.bans", true));

    }



    private boolean chatViolationsEnabled() {

        FileConfiguration config = plugin.getGoliathConfig();

        if (!config.getBoolean("discord-logging.enabled", true)) {

            return false;

        }

        return config.getBoolean("discord-logging.chat-violations.enabled", true);

    }



    private boolean typeEnabled(PunishType type) {

        FileConfiguration config = plugin.getGoliathConfig();

        java.util.List<String> types = config.getStringList("discord-logging.punishments.types");

        if (types.isEmpty()) {

            if (type == PunishType.BAN) {

                return config.getBoolean("discord-logs.bans", true);

            }

            return true;

        }

        if (type == PunishType.BAN && !config.getBoolean("discord-logs.bans", true)) {

            return false;

        }

        return types.stream()

                .map(value -> value.toUpperCase(Locale.ROOT))

                .anyMatch(value -> value.equals(type.name()));

    }



    private String deliveryMode() {

        return plugin.getGoliathConfig().getString("discord-logging.mode", "both").toLowerCase(Locale.ROOT);

    }



    private static boolean usesWebhook(String mode) {

        return mode.equals("webhook") || mode.equals("both");

    }



    private static boolean usesBot(String mode) {

        return mode.equals("bot") || mode.equals("both");

    }



    private String buildPunishmentPayload(Punishment punishment) {

        FileConfiguration config = plugin.getGoliathConfig();

        String username = config.getString("discord-logging.username", "RarSMP Security");

        String avatarUrl = config.getString("discord-logging.avatar-url", "");

        int color = parseColor(config.getString("discord-logging.punishments.colors."

                + punishment.getType().name().toLowerCase(Locale.ROOT),

                defaultPunishmentColor(punishment.getType())));

        String player = DiscordTextUtil.clip(punishment.getPlayerName(), 32);

        String staff = DiscordTextUtil.clip(punishment.getStaffName(), 32);

        String reason = DiscordTextUtil.clip(punishment.getReason(), 900);

        String duration = DiscordTextUtil.formatDuration(punishment);

        String id = DiscordTextUtil.clip(punishment.getId(), 24);

        String head = playerThumbnail(punishment.getPlayerUuid().toString());

        String footerText = embedFooterText(punishment.getType());

        String footerIcon = config.getString("discord-logging.embeds.footer-icon-url", "");



        String description = reason.equals("—") ? "*No reason provided*" : "> " + reason;

        String embed = "{" +

                authorField(player, head) +

                "\"title\":\"" + escape(punishmentTitle(punishment.getType())) + "\"," +

                "\"description\":\"" + escape(description) + "\"," +

                "\"color\":" + color + "," +

                "\"fields\":[" +

                embedField(emoji("staff", "🛡️") + " Staff", staff, true) + "," +

                embedField(emoji("id", "🆔") + " Case", id, true) + "," +

                embedField(emoji("type", "📂") + " Type", punishmentTypeLabel(punishment.getType()), true) + "," +

                embedField(emoji("duration", "⏱️") + " Duration", duration, true) +

                "]," +

                footerField(footerText + " · " + id, footerIcon) +

                "\"timestamp\":\"" + Instant.ofEpochMilli(punishment.getIssuedAt()).toString() + "\"" +

                "}";



        return webhookEnvelope(username, avatarUrl, embed);

    }



    private String buildChatViolationPayload(ChatViolation violation) {

        FileConfiguration config = plugin.getGoliathConfig();

        String username = config.getString("discord-logging.username", "RarSMP Security");

        String avatarUrl = config.getString("discord-logging.avatar-url", "");

        int color = parseColor(config.getString("discord-logging.chat-violations.color", "FF0000"));

        String player = DiscordTextUtil.clip(violation.playerName(), 32);

        String word = DiscordTextUtil.clip(violation.word(), 64);

        String id = violation.id() > 0 ? DiscordTextUtil.clip(String.valueOf(violation.id()), 24) : "—";

        String message = DiscordTextUtil.clip(violation.message(), 900);

        String head = playerThumbnail(violation.playerUuid().toString());

        String footerIcon = config.getString("discord-logging.embeds.footer-icon-url", "");

        String description = message.equals("—") ? "*Empty message*" : "> " + message;



        String embed = "{" +

                authorField(player, head) +

                "\"title\":\"Chat Filter Violation\"," +

                "\"description\":\"" + escape(description) + "\"," +

                "\"color\":" + color + "," +

                "\"fields\":[" +

                embedField(emoji("word", "🚫") + " Blocked", word, true) + "," +

                embedField(emoji("id", "🆔") + " Case", id, true) +

                "]," +

                footerField("RarSMP Chat Filter · " + id, footerIcon) +

                "\"timestamp\":\"" + Instant.ofEpochMilli(violation.timestamp()).toString() + "\"" +

                "}";



        return webhookEnvelope(username, avatarUrl, embed);

    }



    private String emoji(String key, String fallback) {

        String configured = plugin.getGoliathConfig().getString("discord-logging.embeds.emojis." + key, fallback);

        return configured == null || configured.isBlank() ? fallback : configured;

    }



    private String embedFooterText(PunishType type) {

        String configured = plugin.getGoliathConfig().getString("discord-logging.embeds.footer-text", "");

        if (configured != null && !configured.isBlank()) {

            return configured;

        }

        return switch (type) {

            case BAN -> "RarSMP Security";

            case MUTE -> "RarSMP Security";

            case WARN -> "RarSMP Security";

            case KICK -> "RarSMP Security";

            case BLACKLIST -> "RarSMP Security";

            default -> "RarSMP Security";

        };

    }



    private static String punishmentTypeLabel(PunishType type) {

        return switch (type) {

            case BAN -> "Ban";

            case MUTE -> "Mute";

            case WARN -> "Warning";

            case KICK -> "Kick";

            case BLACKLIST -> "Blacklist";

            default -> type.name();

        };

    }



    private static String webhookEnvelope(String username, String avatarUrl, String embedJson) {

        StringBuilder body = new StringBuilder();

        body.append("{\"").append(escape("username")).append("\":\"").append(escape(username)).append("\"");

        if (avatarUrl != null && !avatarUrl.isBlank()) {

            body.append(",\"").append(escape("avatar_url")).append("\":\"").append(escape(avatarUrl)).append("\"");

        }

        body.append(",\"embeds\":[").append(embedJson).append("]}");

        return body.toString();

    }



    private static String embedField(String name, String value, boolean inline) {

        return "{\"name\":\"" + escape(name) + "\",\"value\":\"" + escape("`" + value + "`") + "\",\"inline\":" + inline + "}";

    }



    private static String authorField(String name, String iconUrl) {

        if (iconUrl == null || iconUrl.isBlank()) {

            return "\"author\":{\"name\":\"" + escape(name) + "\"},";

        }

        return "\"author\":{\"name\":\"" + escape(name) + "\",\"icon_url\":\"" + escape(iconUrl) + "\"},";

    }



    private static String footerField(String text, String iconUrl) {

        if (iconUrl != null && !iconUrl.isBlank()) {

            return "\"footer\":{\"text\":\"" + escape(text) + "\",\"icon_url\":\"" + escape(iconUrl) + "\"},";

        }

        return "\"footer\":{\"text\":\"" + escape(text) + "\"},";

    }



    private String playerThumbnail(String uuid) {

        FileConfiguration config = plugin.getGoliathConfig();

        if (!config.getBoolean("discord-logging.player-thumbnail", true)) {

            return "";

        }

        String template = config.getString("discord-logging.thumbnail-url",

                "https://mc-heads.net/avatar/{uuid}/128");

        return template.replace("{uuid}", uuid.replace("-", ""));

    }



    private static String punishmentTitle(PunishType type) {

        return switch (type) {

            case BAN -> "Player Banned";

            case MUTE -> "Player Muted";

            case WARN -> "Player Warned";

            case KICK -> "Player Kicked";

            case BLACKLIST -> "Player Blacklisted";

            default -> "Punishment Issued";

        };

    }



    private static String defaultPunishmentColor(PunishType type) {

        return switch (type) {

            case BAN -> "E22F2F";

            case MUTE -> "F39C12";

            case WARN -> "FF8C42";

            case KICK -> "95A5A6";

            case BLACKLIST -> "992D22";

            default -> "5865F2";

        };

    }



    private static int parseColor(String hex) {

        if (hex == null || hex.isBlank()) {

            return 0xFF0000;

        }

        String cleaned = hex.startsWith("#") ? hex.substring(1) : hex;

        try {

            return Integer.parseInt(cleaned, 16);

        } catch (NumberFormatException ignored) {

            return 0xFF0000;

        }

    }



    private void postWebhook(String jsonBody) {

        String webhookUrl = plugin.getGoliathConfig().getString("discord-logging.webhook-url", "").trim();

        if (webhookUrl.isEmpty()) {

            return;

        }

        plugin.getAsyncExecutor().runAsync(() -> {

            try {

                HttpRequest request = HttpRequest.newBuilder()

                        .uri(URI.create(webhookUrl))

                        .timeout(Duration.ofSeconds(8))

                        .header("Content-Type", "application/json")

                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))

                        .build();

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() >= 300) {

                    plugin.getLogger().warning("Discord webhook failed: HTTP " + response.statusCode());

                }

            } catch (Exception ex) {

                plugin.getLogger().warning("Discord webhook error: " + ex.getMessage());

            }

        });

    }



    private static String escape(String value) {

        return GoliathJson.escape(value);

    }

}


