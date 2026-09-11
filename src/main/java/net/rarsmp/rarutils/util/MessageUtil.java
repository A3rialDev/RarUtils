package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.gui.SettingsGuiItems;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.language.LanguageService;
import net.rarsmp.rarutils.service.PlayerSettingsService;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.regex.Pattern;

public final class MessageUtil {

    private static final Pattern LEGACY_COLOR_PATTERN = Pattern.compile("(?i)(?:&#[0-9a-f]{6}|&[0-9a-fklmnorx])");
    private static final String USAGE_AAAA_PLACEHOLDER = "\uE000";
    private static final String USAGE_GRAY_PLACEHOLDER = "\uE001";
    private static final String PREFIX_TRIANGLE_PLACEHOLDER = "\uE002";

    private MessageUtil() {
    }

    private static RarUtils plugin() {
        return (RarUtils) Bukkit.getPluginManager().getPlugin("RarUtils");
    }

    private static PlayerSettingsService pluginPlayerSettings() {
        RarUtils plugin = plugin();
        return plugin != null ? plugin.getPlayerSettingsService() : null;
    }

    private static LanguageService pluginLanguageService() {
        RarUtils plugin = plugin();
        return plugin != null ? plugin.getLanguageService() : null;
    }

    public static void sendPrefixed(CommandSender recipient, String prefix, String body) {
        sendPrefixed(recipient, prefix, body, MessageDelivery.BOTH);
    }

    public static void sendPrefixed(CommandSender recipient, String prefix, String body, MessageDelivery delivery) {
        sendPrefixed(recipient, prefix, body, delivery, null);
    }

    public static void sendPrefixed(CommandSender recipient, String prefix, String body, MessageDelivery delivery, String messageKey) {
        send(recipient, format(TextUtil.normalizePrefix(prefix), body), delivery, messageKey, null);
    }

    public static void sendPrefixed(CommandSender recipient, String prefix, String body, MessageDelivery delivery,
                                      String messageKey, java.util.Map<String, String> postTranslateReplacements) {
        send(recipient, format(TextUtil.normalizePrefix(prefix), body), delivery, messageKey, postTranslateReplacements);
    }

    /**
     * Sends a setting toggle message. Generic "Enabled"/"Disabled" configs are
     * expanded to include the feature name, e.g. "Chat Messages has been enabled".
     */
    public static void sendSettingToggle(Player player, String prefix, boolean enabled,
                                         FileConfiguration config, String messageKey) {
        String settingKey = settingKeyFromMessageKey(messageKey);
        ConfigurationSection settingSection = config.getConfigurationSection("settings." + settingKey);
        String featureLabel = SettingsGuiItems.featureLabel(settingSection, enabled);
        sendSettingToggle(player, prefix, enabled, config, messageKey, featureLabel);
    }

    public static void sendSettingToggle(Player player, String prefix, boolean enabled,
                                         FileConfiguration config, String messageKey, String featureLabel) {
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        String feature = featureLabel == null || featureLabel.isBlank() ? "Setting" : featureLabel;
        String stateColor = enabled ? "&#55FF55" : "&#888888";
        String statePhrase = stateColor + (enabled ? "ON" : "OFF");

        String body;
        MessageDelivery delivery = MessageDelivery.CHAT;
        if (section != null) {
            String configured = section.getString("message", "");
            if (configured != null && configured.contains("{feature}")) {
                body = configured
                        .replace("{feature}", "&#FFFFFF" + feature)
                        .replace("{state}", statePhrase);
            } else if (isBareToggleLine(configured)) {
                body = "{prefix} &#FFFFFF" + feature + " &#FFFFFFis now " + statePhrase;
            } else if (configured != null && !configured.isBlank()) {
                body = configured;
            } else {
                body = "{prefix} &#FFFFFF" + feature + " &#FFFFFFis now " + statePhrase;
            }
        } else {
            body = "{prefix} &#FFFFFF" + feature + " &#FFFFFFis now " + statePhrase;
        }
        sendPrefixed(player, prefix, body, delivery);
    }

    private static String settingKeyFromMessageKey(String messageKey) {
        if (messageKey.endsWith("-enabled")) {
            return messageKey.substring(0, messageKey.length() - "-enabled".length());
        }
        if (messageKey.endsWith("-disabled")) {
            return messageKey.substring(0, messageKey.length() - "-disabled".length());
        }
        return messageKey;
    }

    private static boolean isBareToggleLine(String message) {
        if (message == null || message.isBlank()) {
            return true;
        }
        String withoutPrefix = message.replace("{prefix}", "").trim();
        String plain = TextUtil.stripLegacyColors(withoutPrefix).trim();
        return plain.equalsIgnoreCase("enabled")
                || plain.equalsIgnoreCase("disabled")
                || plain.equalsIgnoreCase("on")
                || plain.equalsIgnoreCase("off");
    }

    public static void send(CommandSender recipient, String text, MessageDelivery delivery) {
        send(recipient, text, delivery, null, null);
    }

    public static void sendPlayerNotFound(CommandSender recipient, String text) {
        send(recipient, text, MessageDelivery.ACTIONBAR, null, null);
    }

    private static String polishMessage(String body) {
        return stripTrailingDots(body);
    }

    private static String stripTrailingDots(String body) {
        if (body == null || body.isBlank()) {
            return body;
        }
        String result = body.stripTrailing();
        while (result.endsWith(".")) {
            result = result.substring(0, result.length() - 1).stripTrailing();
        }
        return result;
    }

    private static MessageDelivery deliveryFor(String messageKey, String text, MessageDelivery configured) {
        if (isPlayerNotFoundKey(messageKey) || isPlayerNotFoundText(text)) {
            return MessageDelivery.ACTIONBAR;
        }
        return configured;
    }

    private static boolean shouldTranslateSystemMessage(String messageKey) {
        if (messageKey == null || messageKey.isBlank()) {
            return true;
        }
        return !isUsageMessageKey(messageKey);
    }

    private static boolean isPlayerNotFoundKey(String messageKey) {
        if (messageKey == null || messageKey.isBlank()) {
            return false;
        }
        return messageKey.contains("player-not-found")
                || messageKey.equals("msg-not-found")
                || messageKey.equals("pay-player-not-found")
                || messageKey.equals("eco-player-not-found")
                || messageKey.equals("findplayer-not-found");
    }

    private static boolean isPlayerNotFoundText(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String plain = LEGACY_COLOR_PATTERN.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
        return plain.contains("player not found")
                || plain.contains("player was not found")
                || plain.contains("that player is not online")
                || plain.contains("that player was not found")
                || plain.contains("could not find");
    }

    private static void send(CommandSender recipient, String text, MessageDelivery delivery, String messageKey,
                             java.util.Map<String, String> postTranslateReplacements) {
        String polished = polishMessage(normalizeChatColors(text, messageKey));
        if (recipient instanceof Player player && shouldTranslateSystemMessage(messageKey)) {
            LanguageService languageService = pluginLanguageService();
            if (languageService != null
                    && !languageService.getLanguage(player).equalsIgnoreCase(languageService.registry().defaultLanguage())) {
                languageService.translatePlainFast(player, polished, translated ->
                        deliverMessage(recipient, applyPostTranslate(translated, postTranslateReplacements),
                                delivery, messageKey));
                return;
            }
            if (languageService != null) {
                polished = languageService.translatePlain(player, polished);
            }
        }
        deliverMessage(recipient, applyPostTranslate(polished, postTranslateReplacements), delivery, messageKey);
    }

    private static String applyPostTranslate(String text, java.util.Map<String, String> replacements) {
        if (text == null || replacements == null || replacements.isEmpty()) {
            return text;
        }
        String result = text;
        for (java.util.Map.Entry<String, String> entry : replacements.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private static void deliverMessage(CommandSender recipient, String polished, MessageDelivery delivery, String messageKey) {
        MessageDelivery resolved = deliveryFor(messageKey, polished, delivery);
        if (recipient instanceof Player player && pluginPlayerSettings() != null) {
            resolved = pluginPlayerSettings().filterDelivery(player, resolved);
            if (resolved == null) {
                return;
            }
        }
        Component line = recipient instanceof Player player
                ? TextUtil.parse(polished, null)
                : TextUtil.parse(polished);
        // The action bar always drops the plugin prefix for a clean look; chat still keeps it.
        String actionBarText = stripPrefixForActionBar(polished);
        Component actionBarLine = recipient instanceof Player player
                ? TextUtil.parse(actionBarText, null)
                : TextUtil.parse(actionBarText);
        switch (resolved) {
            case CHAT -> recipient.sendMessage(line);
            case ACTIONBAR -> {
                if (recipient instanceof Player player) {
                    player.sendActionBar(actionBarLine);
                } else {
                    recipient.sendMessage(actionBarLine);
                }
            }
            case BOTH -> {
                recipient.sendMessage(line);
                if (recipient instanceof Player player) {
                    player.sendActionBar(actionBarLine);
                }
            }
        }
    }

    /** Removes the leading feature prefix (up to and including its ▶ separator) for action-bar text. */
    private static String stripPrefixForActionBar(String polished) {
        if (polished == null) {
            return null;
        }
        int idx = polished.indexOf('▶');
        if (idx < 0) {
            return polished;
        }
        return polished.substring(idx + 1).stripLeading();
    }

    /** Gray filler text becomes white; teleport success and usage labels stay gray. */
    public static String normalizeChatColors(String body, String messageKey) {
        if (body == null || body.isBlank()) {
            return body;
        }
        if (shouldKeepGrayBody(body, messageKey)) {
            return body;
        }
        String protectedBody = body
                .replace(TextUtil.PREFIX_TRIANGLE, PREFIX_TRIANGLE_PLACEHOLDER)
                .replace("&#888888▶", PREFIX_TRIANGLE_PLACEHOLDER)
                .replace("&7▶", PREFIX_TRIANGLE_PLACEHOLDER)
                .replace("&#AAAAAAUsage:", USAGE_AAAA_PLACEHOLDER)
                .replace("&7Usage:", USAGE_GRAY_PLACEHOLDER);
        protectedBody = protectedBody
                .replace("&#AAAAAA", "&#FFFFFF")
                .replace("&7", "&f");
        return protectedBody
                .replace(PREFIX_TRIANGLE_PLACEHOLDER, TextUtil.PREFIX_TRIANGLE)
                .replace(USAGE_AAAA_PLACEHOLDER, "&#AAAAAAUsage:")
                .replace(USAGE_GRAY_PLACEHOLDER, "&7Usage:");
    }

    private static boolean shouldKeepGrayBody(String body, String messageKey) {
        if (messageKey != null) {
            if ("teleport-success".equals(messageKey)
                    || messageKey.startsWith("success")
                    || messageKey.contains("countdown")) {
                return true;
            }
        }
        if (body == null || body.isBlank()) {
            return false;
        }
        String plain = LEGACY_COLOR_PATTERN.matcher(body).replaceAll("").toLowerCase(Locale.ROOT);
        return plain.contains("successfully teleported")
                || plain.contains("teleport successful")
                || plain.contains("teleported successfully")
                || plain.contains("successfully teleported to spawn")
                || plain.contains("successfully warped")
                || plain.contains("teleporting in")
                || plain.contains("teleporting to");
    }

    public static String format(String prefix, String body) {
        String normalizedPrefix = prefix == null ? "" : prefix;
        if (body.contains("{prefix}")) {
            return body.replace("{prefix}", normalizedPrefix).replaceFirst("^\\s+", "");
        }
        if (body.startsWith("&") || body.startsWith("&#")) {
            return body;
        }
        if (normalizedPrefix.isBlank()) {
            return body;
        }
        return normalizedPrefix + " " + body;
    }

    public static void sendUsage(CommandSender recipient, FileConfiguration config, String messageKey) {
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        String command = null;
        if (section != null) {
            command = section.getString("command");
            if (command == null || command.isBlank()) {
                command = extractUsageCommand(section.getString("message", ""));
            }
        }
        if (command == null || command.isBlank()) {
            command = extractUsageCommand(config.getString("messages." + messageKey, ""));
        }
        if (command == null || command.isBlank()) {
            return;
        }
        recipient.sendMessage(TextUtil.parse(usageLabel(config.getString("prefix", ""))));
        if (!command.startsWith("/")) {
            command = "/" + command;
        }
        recipient.sendMessage(TextUtil.parse("&7" + command));
    }

    public static void sendUsage(CommandSender recipient, String prefix, String command) {
        recipient.sendMessage(TextUtil.parse(usageLabel(prefix)));
        if (!command.startsWith("/")) {
            command = "/" + command;
        }
        recipient.sendMessage(TextUtil.parse("&7" + command));
    }

    private static String usageLabel(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "";
        }
        return prefix.replaceAll("\\s*&#888888▶\\s*$", "")
                .replaceAll("\\s*&[89a-f]▶\\s*$", "")
                .replaceAll("\\s*▶️\\s*$", "")
                .trim();
    }

    private static String extractUsageCommand(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String stripped = message.replace("{prefix}", "")
                .replaceAll("(?i)usage:\\s*", "")
                .replaceAll("&#[0-9a-f]{6}", "")
                .replaceAll("&[0-9a-fklmnorx]", "")
                .trim();
        int slash = stripped.indexOf('/');
        if (slash < 0) {
            return "";
        }
        return stripped.substring(slash).trim();
    }

    public static void sendFeature(CommandSender recipient, FileConfiguration config, String messageKey, String... replacements) {
        if (isUsageMessageKey(messageKey) && replacements.length == 0) {
            sendUsage(recipient, config, messageKey);
            return;
        }
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        String afkPrefix = TextUtil.normalizePrefix(config.getString("afk-prefix", prefix));
        String body = section != null
                ? section.getString("message", "")
                : "";
        if (body.isEmpty()) {
            return;
        }
        body = body.replace("{afk-prefix}", afkPrefix);
        String accent = config.getString("accent", "");
        if (!accent.isEmpty()) {
            body = body.replace("{accent}", accent);
        }
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "CHAT"))
                : MessageDelivery.CHAT;
        // Optional separate action-bar text: when present, chat shows `message` (with prefix)
        // and the action bar shows this instead (no prefix), so the two can read differently.
        String actionbar = section != null ? section.getString("actionbar", "") : "";
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            String key = replacements[i];
            if (!key.startsWith("{")) {
                key = "{" + key + "}";
            }
            body = body.replace(key, replacements[i + 1]);
            if (!actionbar.isEmpty()) {
                actionbar = actionbar.replace(key, replacements[i + 1]);
            }
        }
        if (!actionbar.isEmpty()) {
            if (delivery != MessageDelivery.ACTIONBAR) {
                sendPrefixed(recipient, prefix, body, MessageDelivery.CHAT, messageKey);
            }
            send(recipient, actionbar, MessageDelivery.ACTIONBAR, messageKey, null);
            return;
        }
        delivery = deliveryFor(messageKey, body, delivery);
        sendPrefixed(recipient, prefix, body, delivery, messageKey);
    }

    public static boolean isUsageKey(String messageKey) {
        return isUsageMessageKey(messageKey);
    }

    private static boolean isUsageMessageKey(String messageKey) {
        if (messageKey == null || messageKey.isBlank()) {
            return false;
        }
        return messageKey.equals("usage")
                || messageKey.startsWith("usage-")
                || messageKey.endsWith("-usage")
                || messageKey.equals("command-usage")
                || messageKey.equals("give-usage")
                || messageKey.equals("clear-usage")
                || messageKey.equals("gui-usage")
                || messageKey.equals("rarutils-usage")
                || messageKey.equals("move-usage")
                || messageKey.equals("reload-usage");
    }
}
