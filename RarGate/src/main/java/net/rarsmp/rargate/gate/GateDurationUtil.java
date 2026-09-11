package net.rarsmp.rargate.gate;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GateDurationUtil {

    private static final Pattern DURATION = Pattern.compile("(\\d+)([smhdwy])");

    private GateDurationUtil() {
    }

    static long parseDuration(String input) {
        if (input == null) {
            return -1L;
        }
        String lower = input.toLowerCase(Locale.ROOT).trim();
        if (lower.equals("perm") || lower.equals("permanent") || lower.equals("-1")) {
            return -1L;
        }
        long ms = 0L;
        Matcher matcher = DURATION.matcher(lower);
        while (matcher.find()) {
            long val = Long.parseLong(matcher.group(1));
            ms += switch (matcher.group(2)) {
                case "s" -> val * 1_000L;
                case "m" -> val * 60_000L;
                case "h" -> val * 3_600_000L;
                case "d" -> val * 86_400_000L;
                case "w" -> val * 604_800_000L;
                case "y" -> val * 31_536_000_000L;
                default -> 0L;
            };
        }
        return ms <= 0L ? -1L : System.currentTimeMillis() + ms;
    }

    static String label(String durationArg) {
        long expiresAt = parseDuration(durationArg);
        if (expiresAt <= 0L) {
            return "Permanent";
        }
        return formatDuration(Math.max(0L, expiresAt - System.currentTimeMillis())).trim();
    }

    static String formatDuration(long ms) {
        long s = ms / 1000L;
        if (s < 60L) {
            return s + "s";
        }
        long m = s / 60L;
        s %= 60L;
        if (m < 60L) {
            return m + "m" + (s > 0L ? " " + s + "s" : "");
        }
        long h = m / 60L;
        m %= 60L;
        if (h < 24L) {
            return h + "h" + (m > 0L ? " " + m + "m" : "");
        }
        long d = h / 24L;
        h %= 24L;
        if (d < 7L) {
            return d + "d" + (h > 0L ? " " + h + "h" : "");
        }
        long w = d / 7L;
        d %= 7L;
        return w + "w" + (d > 0L ? " " + d + "d" : "");
    }
}
