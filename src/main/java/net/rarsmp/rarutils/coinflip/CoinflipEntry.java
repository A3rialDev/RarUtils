package net.rarsmp.rarutils.coinflip;

import java.util.UUID;

public final class CoinflipEntry {

    private final UUID creatorId;
    private final String creatorName;
    private final double amount;
    private final long createdAt;

    public CoinflipEntry(UUID creatorId, String creatorName, double amount, long createdAt) {
        this.creatorId = creatorId;
        this.creatorName = creatorName;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    public UUID creatorId() {
        return creatorId;
    }

    public String creatorName() {
        return creatorName;
    }

    public double amount() {
        return amount;
    }

    public long createdAt() {
        return createdAt;
    }
}
