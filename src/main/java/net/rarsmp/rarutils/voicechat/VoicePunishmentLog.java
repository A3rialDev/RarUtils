package net.rarsmp.rarutils.voicechat;

import java.util.UUID;

/** Voice-only moderation action — not a RarUtils text/chat mute. */
public record VoicePunishmentLog(
        String id,
        UUID playerUuid,
        String playerName,
        String reason,
        String staffName,
        long issuedAt,
        long expiresAt
) {
    public boolean isPermanent() {
        return expiresAt <= 0L;
    }

    public String expiresLabel() {
        if (isPermanent()) {
            return "Permanent";
        }
        long remaining = expiresAt - System.currentTimeMillis();
        if (remaining <= 0) {
            return "Expired";
        }
        long minutes = remaining / 60_000L;
        if (minutes >= 60) {
            return (minutes / 60) + "h";
        }
        return Math.max(1, minutes) + "m";
    }
}
