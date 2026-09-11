package net.rarsmp.rarutils.punish;

import java.util.Locale;

public final class PunishmentResolver {

    private PunishmentResolver() {
    }

    public static boolean isIdentifier(String arg) {
        if (arg == null || arg.isBlank()) {
            return false;
        }
        String trimmed = arg.trim();
        return trimmed.startsWith("#")
                || trimmed.startsWith("P-")
                || trimmed.matches("(?i)^[0-9a-f]+$");
    }
}
