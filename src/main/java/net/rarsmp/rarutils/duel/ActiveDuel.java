package net.rarsmp.rarutils.duel;

import java.util.UUID;

public final class ActiveDuel {

    private final UUID playerOne;
    private final UUID playerTwo;
    private final double wager;
    private final String arenaName;
    private final String replayId;
    private boolean drawRequestedOne;
    private boolean drawRequestedTwo;
    private long fightStartMs;

    public ActiveDuel(UUID playerOne, UUID playerTwo, double wager, String arenaName, String replayId) {
        this.playerOne = playerOne;
        this.playerTwo = playerTwo;
        this.wager = wager;
        this.arenaName = arenaName;
        this.replayId = replayId;
    }

    public UUID playerOne() {
        return playerOne;
    }

    public UUID playerTwo() {
        return playerTwo;
    }

    public double wager() {
        return wager;
    }

    public String arenaName() {
        return arenaName;
    }

    public String replayId() {
        return replayId;
    }

    public long fightStartMs() {
        return fightStartMs;
    }

    public void markFightStarted() {
        this.fightStartMs = System.currentTimeMillis();
    }

    public boolean involves(UUID uuid) {
        return playerOne.equals(uuid) || playerTwo.equals(uuid);
    }

    public UUID opponent(UUID uuid) {
        if (playerOne.equals(uuid)) {
            return playerTwo;
        }
        if (playerTwo.equals(uuid)) {
            return playerOne;
        }
        return null;
    }

    public boolean isDrawRequested(UUID uuid) {
        if (playerOne.equals(uuid)) {
            return drawRequestedOne;
        }
        if (playerTwo.equals(uuid)) {
            return drawRequestedTwo;
        }
        return false;
    }

    public void setDrawRequested(UUID uuid, boolean requested) {
        if (playerOne.equals(uuid)) {
            drawRequestedOne = requested;
        } else if (playerTwo.equals(uuid)) {
            drawRequestedTwo = requested;
        }
    }

    public boolean bothRequestedDraw() {
        return drawRequestedOne && drawRequestedTwo;
    }
}
