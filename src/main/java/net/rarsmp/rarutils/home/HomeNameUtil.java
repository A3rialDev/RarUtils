package net.rarsmp.rarutils.home;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.util.TextUtil;

import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

public final class HomeNameUtil {

    private static final Pattern INLINE_HEX = Pattern.compile("(?i)(?<!&)#([0-9a-f]{6})(?=[0-9a-zA-Z])");
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("(?i)(?:&#[0-9a-f]{6}|#[0-9a-f]{6}|&[0-9a-fklmnorx])");
    private static final String DEFAULT_ACCENT = "&#FF8C42";

    private HomeNameUtil() {
    }

    /** Default numbered home: accent-colored {@code Home} + number in the same accent. */
    public static String defaultName(int number, String accent) {
        return buildDisplayName(accent, String.valueOf(number), null);
    }

    /**
     * Rename input replaces only the part after {@code Home} (e.g. {@code 1} → {@code Farm}).
     * {@code Home} always stays accent-colored; suffix keeps user colors or inherits the accent.
     */
    public static String withHomePrefix(String raw, String accent) {
        String normalized = normalize(raw);
        if (isBlank(normalized)) {
            return coloredHomeWord(accent);
        }

        String suffixPlain = suffixPlain(normalized);
        if (suffixPlain.isBlank()) {
            return coloredHomeWord(accent);
        }

        if (hasColorCodes(normalized)) {
            String suffixColored = coloredSuffix(normalized, suffixPlain);
            return buildDisplayName(accent, null, suffixColored);
        }

        return buildDisplayName(accent, suffixPlain, null);
    }

    public static String withHomePrefix(String raw) {
        return withHomePrefix(raw, DEFAULT_ACCENT);
    }

    /** Colored string for chat/actionbar placeholders. */
    public static String forMessage(String stored, String accent) {
        return formatStored(stored, accent);
    }

    /** Normalizes rename input: trim, § → &, bare #RRGGBB before letters → &#RRGGBB. */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim().replace('§', '&');
        return INLINE_HEX.matcher(value).replaceAll("&#$1");
    }

    public static String plain(String raw) {
        return TextUtil.stripLegacyColors(normalize(raw));
    }

    public static boolean isBlank(String raw) {
        return plain(raw).isBlank();
    }

    public static boolean hasColorCodes(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        return LEGACY_CODE_PATTERN.matcher(normalize(raw)).find();
    }

    public static boolean exceedsPlainLength(String raw, int maxPlain) {
        return plain(raw).length() > maxPlain;
    }

    public static boolean nameTaken(Collection<String> existing, String candidate, String ignoreName) {
        String plainCandidate = plain(candidate).toLowerCase(Locale.ROOT);
        if (plainCandidate.isBlank()) {
            return true;
        }
        for (String existingName : existing) {
            if (existingName == null) {
                continue;
            }
            if (ignoreName != null && existingName.equalsIgnoreCase(ignoreName)) {
                continue;
            }
            if (plain(existingName).equalsIgnoreCase(plainCandidate)) {
                return true;
            }
        }
        return false;
    }

    public static boolean matches(String stored, String query) {
        if (stored == null || query == null) {
            return false;
        }
        if (stored.equalsIgnoreCase(query)) {
            return true;
        }
        return plain(stored).equalsIgnoreCase(plain(query));
    }

    /** GUI bed/dye label — orange {@code Home}, white or custom suffix; static labels use GUI caps. */
    public static Component displayName(String template, String homeName, String accent) {
        if (homeName == null || homeName.isBlank()) {
            return TextUtil.parseGuiItemName(template == null ? "" : template);
        }
        String formatted = formatStored(homeName, accent);
        if (template == null || template.isBlank() || "{name}".equals(template.trim())) {
            return TextUtil.parse(formatted);
        }
        return TextUtil.parse(template.replace("{name}", formatted));
    }

    public static Component displayName(String template, String homeName) {
        return displayName(template, homeName, DEFAULT_ACCENT);
    }

    private static String formatStored(String stored, String accent) {
        String normalized = normalize(stored);
        String suffixPlain = suffixPlain(normalized);
        if (suffixPlain.isBlank()) {
            return coloredHomeWord(accent);
        }
        if (hasColorCodes(normalized)) {
            return buildDisplayName(accent, null, coloredSuffix(normalized, suffixPlain));
        }
        return buildDisplayName(accent, suffixPlain, null);
    }

    /** {@code accent + Home + suffix} — suffix inherits the accent unless the user set colors. */
    private static String buildDisplayName(String accent, String plainSuffix, String coloredSuffix) {
        String home = coloredHomeWord(accent);
        if (coloredSuffix != null && !coloredSuffix.isBlank()) {
            return home + " " + coloredSuffix.trim();
        }
        if (plainSuffix != null && !plainSuffix.isBlank()) {
            return home + " " + plainSuffix.trim();
        }
        return home;
    }

    private static String coloredHomeWord(String accent) {
        return normalizeAccent(accent) + "Home";
    }

    private static String suffixPlain(String normalized) {
        return plain(suffixColoredPart(normalized)).trim();
    }

    private static String coloredSuffix(String normalized, String suffixPlain) {
        if (suffixPlain.isBlank()) {
            return "";
        }
        return suffixColoredPart(normalized).trim();
    }

    /**
     * Splits off the leading "Home" word (with surrounding color codes) from a stored or typed name.
     * Codes between "Home" and a space were old prefix styling and are dropped so the suffix inherits
     * the accent; codes glued straight onto the suffix are user-chosen and kept.
     */
    private static String suffixColoredPart(String normalized) {
        if (normalized == null) {
            return "";
        }
        String value = normalized.trim();
        int i = skipColorCodes(value, 0);
        if (!value.regionMatches(true, i, "home", 0, 4)) {
            return value;
        }
        int j = i + 4;
        if (j >= value.length()) {
            return "";
        }
        int k = skipColorCodes(value, j);
        if (k < value.length() && value.charAt(k) == ' ') {
            while (k < value.length() && value.charAt(k) == ' ') {
                k++;
            }
            return value.substring(k);
        }
        if (k >= value.length()) {
            return "";
        }
        if (k > j) {
            return value.substring(j);
        }
        // plain letters right after "home" (e.g. "homestead") — not a Home prefix
        return value;
    }

    private static String normalizeAccent(String accent) {
        if (accent == null || accent.isBlank()) {
            return DEFAULT_ACCENT;
        }
        String value = accent.trim();
        if (value.startsWith("#") && value.length() == 7) {
            return "&#" + value.substring(1);
        }
        return value;
    }

    /** Advances past any legacy/hex color codes starting at {@code index}. */
    private static int skipColorCodes(String value, int index) {
        while (index < value.length() && value.charAt(index) == '&' && index + 1 < value.length()) {
            char code = value.charAt(index + 1);
            if (code == '#' && index + 8 <= value.length()) {
                index += 8;
                continue;
            }
            if ("0123456789abcdefklmnorx".indexOf(Character.toLowerCase(code)) >= 0) {
                index += 2;
                continue;
            }
            break;
        }
        return index;
    }
}
