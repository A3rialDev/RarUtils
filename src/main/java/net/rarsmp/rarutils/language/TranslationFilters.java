package net.rarsmp.rarutils.language;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Decides which text segments should be sent to the translation API. */
final class TranslationFilters {

    private static final Pattern BRAND_WORDS = Pattern.compile("(?i)^(DISCORD|STORE|APPLY|RARSMP)$");
    private static final Pattern NUMERIC = Pattern.compile("^[\\d\\s,.+\\-msdh%]+$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PLACEHOLDER = Pattern.compile("^%[^%]+%$");
    private static final Pattern MINECRAFT_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,16}$");
    private static final Set<String> FIXED_GAME_TERMS = Set.of(
            "creative", "survival", "spectator", "adventure", "member", "online", "offline"
    );
    /** Rank tags and group names (MEMBER, VIP+, etc.) — never send to the translator. */
    private static final Pattern RANK_LIKE = Pattern.compile("^[A-Z0-9_+\\[\\]()\\-]{2,24}$");

    /** Labels whose value after {@code :} must stay untranslated (names, stats, numbers, ranks). */
    private static final Set<String> VALUE_PRESERVE_LABELS = Set.of(
            "name", "rank", "team", "ping", "kills", "deaths", "playtime", "keyall", "online", "season", "member",
            "link");

    private TranslationFilters() {
    }

    static boolean isPlaceholderToken(String text) {
        return text != null && PLACEHOLDER.matcher(text.trim()).matches();
    }

    static boolean shouldTranslateSegment(String text) {
        if (text == null) {
            return false;
        }
        String stripped = text.strip();
        if (stripped.isEmpty()) {
            return false;
        }
        if (isPlaceholderToken(stripped)) {
            return false;
        }
        if (TranslationLinks.isStaticLink(stripped)) {
            return false;
        }
        if (BRAND_WORDS.matcher(stripped).matches()) {
            return false;
        }
        if (NUMERIC.matcher(stripped).matches()) {
            return false;
        }
        if (FIXED_GAME_TERMS.contains(stripped.toLowerCase(Locale.ROOT))) {
            return false;
        }
        if (MINECRAFT_USERNAME.matcher(stripped).matches()) {
            return false;
        }
        if (RANK_LIKE.matcher(stripped).matches()) {
            return false;
        }
        if (stripped.equals("—") || stripped.equals("-") || stripped.equals("□") || stripped.equals("■") || stripped.equals("▪")) {
            return false;
        }
        if (stripped.length() <= 2 && !stripped.matches("(?i)[a-z]{2,}")) {
            return false;
        }
        for (int i = 0; i < stripped.length(); i++) {
            if (Character.isLetter(stripped.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * When non-null, only the label before {@code :} is translated (value preserved).
     * Rank and other non-listed labels translate the full segment including the rank name.
     */
    static String splitLabelValue(String stripped) {
        int colon = stripped.indexOf(':');
        if (colon <= 0) {
            return null;
        }
        String label = stripped.substring(0, colon).trim();
        if (label.isEmpty()) {
            return null;
        }
        // Allow "Name:" with no value yet — still translate the label only.
        if (colon >= stripped.length() - 1) {
            return label;
        }
        if (!shouldTranslateSegment(label)) {
            return null;
        }
        if (!shouldPreserveValueAfterLabel(label)) {
            return null;
        }
        return label;
    }

    private static boolean shouldPreserveValueAfterLabel(String label) {
        return VALUE_PRESERVE_LABELS.contains(label.toLowerCase(Locale.ROOT));
    }
}
