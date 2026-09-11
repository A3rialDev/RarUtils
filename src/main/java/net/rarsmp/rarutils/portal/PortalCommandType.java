package net.rarsmp.rarutils.portal;

import java.util.Locale;

enum PortalCommandType {
    WARP,
    RTP,
    AFK;

    static PortalCommandType fromCommand(String command) {
        String normalized = PortalZoneService.normalizeCommand(command);
        if (normalized.isBlank()) {
            return null;
        }
        String[] parts = normalized.split("\\s+");
        String base = parts[0].toLowerCase(Locale.ROOT);
        return switch (base) {
            case "warp" -> parts.length >= 2 ? WARP : null;
            case "rtp", "wildtp" -> parts.length >= 2 ? RTP : null;
            case "afk" -> AFK;
            default -> null;
        };
    }
}
