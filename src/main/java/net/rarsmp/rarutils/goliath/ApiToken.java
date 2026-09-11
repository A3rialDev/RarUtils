package net.rarsmp.rarutils.goliath;

import java.util.UUID;

public record ApiToken(
        String token,
        UUID playerUuid,
        String playerName,
        String colorHex,
        long createdAt
) {
}
