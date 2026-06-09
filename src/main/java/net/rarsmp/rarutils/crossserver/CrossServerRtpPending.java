package net.rarsmp.rarutils.crossserver;

import java.util.UUID;

public record CrossServerRtpPending(
        UUID playerUuid,
        String targetServer,
        String worldName,
        int x,
        int z,
        String regionKey,
        String regionDisplay,
        long createdAtMillis
) {

    private static final String SEP = "\u001f";

    public String serialize() {
        return playerUuid + SEP
                + nullSafe(targetServer) + SEP
                + nullSafe(worldName) + SEP
                + x + SEP
                + z + SEP
                + nullSafe(regionKey) + SEP
                + nullSafe(regionDisplay) + SEP
                + createdAtMillis;
    }

    public static CrossServerRtpPending deserialize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String[] parts = raw.split(SEP, -1);
        if (parts.length < 8) {
            return null;
        }
        try {
            return new CrossServerRtpPending(
                    UUID.fromString(parts[0]),
                    parts[1],
                    parts[2],
                    Integer.parseInt(parts[3]),
                    Integer.parseInt(parts[4]),
                    parts[5],
                    parts[6],
                    Long.parseLong(parts[7]));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
