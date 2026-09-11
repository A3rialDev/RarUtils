package net.rarsmp.rarutils.duel;

import java.util.UUID;

public record DuelRequest(UUID challengerId, String challengerName, UUID targetId, String targetName,
                          double wager, long createdAtMillis) {

    public boolean isExpired(long expireMillis) {
        return System.currentTimeMillis() - createdAtMillis > expireMillis;
    }
}
