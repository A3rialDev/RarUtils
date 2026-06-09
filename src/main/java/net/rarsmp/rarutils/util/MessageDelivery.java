package net.rarsmp.rarutils.util;

import java.util.Locale;

public enum MessageDelivery {
    CHAT,
    ACTIONBAR,
    BOTH;

    public static MessageDelivery fromConfig(String value) {
        if (value == null || value.isBlank()) {
            return BOTH;
        }
        return switch (value.toUpperCase(Locale.ROOT)) {
            case "CHAT" -> CHAT;
            case "ACTIONBAR" -> ACTIONBAR;
            default -> BOTH;
        };
    }
}
