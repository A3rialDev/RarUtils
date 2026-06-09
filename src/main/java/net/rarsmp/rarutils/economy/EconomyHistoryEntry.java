package net.rarsmp.rarutils.economy;

import java.util.UUID;

public record EconomyHistoryEntry(
        long id,
        UUID targetUuid,
        String targetName,
        UUID actorUuid,
        String actorName,
        EconomyHistoryType type,
        double amount,
        double balanceAfter,
        String detail,
        long timestamp
) {
}
