package net.rarsmp.rarutils.tpa;

import java.util.UUID;

public final class TpaRequest {

    private final String id;
    private final UUID senderUuid;
    private final UUID receiverUuid;
    private final String senderName;
    private final String receiverName;
    private final TpaType type;
    private final long createdAt;
    private final long expiresAt;

    public TpaRequest(String id, UUID senderUuid, UUID receiverUuid,
                      String senderName, String receiverName,
                      TpaType type, long expireSeconds) {
        this.id = id;
        this.senderUuid = senderUuid;
        this.receiverUuid = receiverUuid;
        this.senderName = senderName;
        this.receiverName = receiverName;
        this.type = type;
        this.createdAt = System.currentTimeMillis();
        this.expiresAt = this.createdAt + (expireSeconds * 1000L);
    }

    public boolean isExpired() {
        return System.currentTimeMillis() > expiresAt;
    }

    public String getId() {
        return id;
    }

    public UUID getSenderUuid() {
        return senderUuid;
    }

    public UUID getReceiverUuid() {
        return receiverUuid;
    }

    public String getSenderName() {
        return senderName;
    }

    public String getReceiverName() {
        return receiverName;
    }

    public TpaType getType() {
        return type;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
