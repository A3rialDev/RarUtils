package net.rarsmp.rarutils.economy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EconomyAmountParser {

    private static final List<String> TAB_SUGGESTIONS = List.of(
            "100", "500", "1k", "5k", "10k", "50k", "100k", "250k", "500k",
            "1m", "5m", "10m", "100m", "1b", "1t", "1000000", "10000000");

    private EconomyAmountParser() {
    }

    /**
     * Parses economy amounts like {@code 1000}, {@code 10000000}, {@code 1k}, {@code 2.5m}, {@code 1b}, {@code 1t}.
     */
    public static Double parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String input = raw.trim()
                .replace(",", "")
                .replace("_", "")
                .replace("$", "");
        if (input.isEmpty()) {
            return null;
        }

        char suffix = Character.toLowerCase(input.charAt(input.length() - 1));
        if (suffix == 'k' || suffix == 'm' || suffix == 'b' || suffix == 't') {
            String numberPart = input.substring(0, input.length() - 1).trim();
            if (numberPart.isEmpty()) {
                return null;
            }
            try {
                double base = Double.parseDouble(numberPart);
                double multiplier = switch (suffix) {
                    case 'k' -> 1_000d;
                    case 'm' -> 1_000_000d;
                    case 'b' -> 1_000_000_000d;
                    default -> 1_000_000_000_000d;
                };
                double value = base * multiplier;
                return isValid(value) ? value : null;
            } catch (NumberFormatException ex) {
                return null;
            }
        }

        try {
            double value = Double.parseDouble(input);
            return isValid(value) ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static List<String> tabComplete(String prefix) {
        String needle = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : TAB_SUGGESTIONS) {
            if (option.toLowerCase(Locale.ROOT).startsWith(needle)) {
                matches.add(option);
            }
        }
        return matches;
    }

    private static boolean isValid(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
