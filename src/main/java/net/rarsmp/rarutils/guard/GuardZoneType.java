package net.rarsmp.rarutils.guard;

import java.util.Locale;

public enum GuardZoneType {
    GUARD,
    AFK,
    RTP,
    CUSTOM;

    public String displayName() {
        return switch (this) {
            case GUARD -> "Spawn";
            case AFK -> "AFK";
            case RTP -> "RTP";
            case CUSTOM -> "Custom";
        };
    }

    public String configKey() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static boolean isTypeKeyword(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "spawn", "safezone", "safe", "guard" -> true;
            case "afk", "rtp", "custom" -> true;
            default -> {
                try {
                    valueOf(raw.toUpperCase(Locale.ROOT));
                    yield true;
                } catch (IllegalArgumentException ex) {
                    yield false;
                }
            }
        };
    }

    public static GuardZoneType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return GUARD;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "spawn", "safezone", "safe", "guard" -> GUARD;
            case "afk" -> AFK;
            case "rtp" -> RTP;
            case "custom" -> CUSTOM;
            default -> valueOf(raw.toUpperCase(Locale.ROOT));
        };
    }
}
