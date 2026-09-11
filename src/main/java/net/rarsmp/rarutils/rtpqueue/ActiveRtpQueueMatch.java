package net.rarsmp.rarutils.rtpqueue;

import java.util.UUID;

public final class ActiveRtpQueueMatch {

    private final UUID playerOne;
    private final UUID playerTwo;

    public ActiveRtpQueueMatch(UUID playerOne, UUID playerTwo) {
        this.playerOne = playerOne;
        this.playerTwo = playerTwo;
    }

    public UUID opponent(UUID playerId) {
        if (playerOne.equals(playerId)) {
            return playerTwo;
        }
        if (playerTwo.equals(playerId)) {
            return playerOne;
        }
        return null;
    }

    public boolean involves(UUID playerId) {
        return playerOne.equals(playerId) || playerTwo.equals(playerId);
    }
}
