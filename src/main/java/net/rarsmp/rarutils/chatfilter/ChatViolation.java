package net.rarsmp.rarutils.chatfilter;

import java.util.UUID;

public record ChatViolation(
        int id,
        UUID playerUuid,
        String playerName,
        String word,
        String message,
        long timestamp
) {
}
