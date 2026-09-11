package net.rarsmp.rarutils.util;

public final class NameScrambleUtil {

    private NameScrambleUtil() {
    }

    /** Legacy obfuscated formatting so the client renders unreadable animated glyphs. */
    public static String obfuscate(String plain) {
        if (plain == null || plain.isBlank()) {
            return plain == null ? "" : plain;
        }
        return "&k" + plain + "&r";
    }

    /** Obfuscates visible text while keeping leading color/format codes. */
    public static String obfuscateFormatted(String formatted) {
        if (formatted == null || formatted.isBlank()) {
            return formatted == null ? "" : formatted;
        }
        String plain = net.rarsmp.rarutils.util.TextUtil.stripLegacyColors(formatted);
        if (plain.isBlank()) {
            return formatted;
        }
        String colorPrefix = formatted.substring(0, formatted.length() - plain.length());
        return colorPrefix + "&k" + plain + "&r";
    }

    public static String hiddenMoney() {
        return obfuscate("???");
    }
}
