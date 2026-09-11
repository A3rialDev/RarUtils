package net.rarsmp.rarutils.discord;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.util.TextUtil;

import java.util.regex.Pattern;

public final class DiscordTextUtil {

    private static final Pattern BRACKET_PREFIX = Pattern.compile(
            "\\[(?:RARSUS|RARSMP|RARUTILS|ANTICHEAT|SECURITY|VULCAN)\\]\\s*",
            Pattern.CASE_INSENSITIVE);
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private DiscordTextUtil() {
    }

    public static String stripForDiscord(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String plain;
        try {
            Component component = TextUtil.parse(input);
            plain = PLAIN.serialize(component);
        } catch (Exception ignored) {
            plain = TextUtil.stripLegacyColors(input);
        }
        if (plain == null || plain.isBlank()) {
            plain = TextUtil.stripLegacyColors(input);
        }
        plain = BRACKET_PREFIX.matcher(plain).replaceAll("");
        plain = plain.replace('\uFE0F', ' ');
        return plain.replaceAll("\\s+", " ").trim();
    }

    public static String clip(String input, int max) {
        String cleaned = stripForDiscord(input);
        if (cleaned.isEmpty()) {
            return "—";
        }
        if (cleaned.length() <= max) {
            return cleaned;
        }
        return cleaned.substring(0, Math.max(0, max - 1)) + "…";
    }

    public static String formatDuration(Punishment punishment) {
        if (punishment == null) {
            return "—";
        }
        PunishType type = punishment.getType();
        if (type == PunishType.WARN || type == PunishType.KICK) {
            return "—";
        }
        if (punishment.isPermanent()) {
            return "Permanent";
        }
        String label = punishment.getFormattedExpiresAt();
        return label == null || label.isBlank() ? "Temporary" : stripForDiscord(label);
    }
}
