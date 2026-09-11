package net.rarsmp.rarutils.goliath;

import java.util.UUID;

public record DuelReplay(
        String id,
        UUID winnerUuid,
        String winnerName,
        UUID loserUuid,
        String loserName,
        double wager,
        long finishedAt,
        boolean forfeit
) {
}
