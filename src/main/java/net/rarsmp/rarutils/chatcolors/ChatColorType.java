package net.rarsmp.rarutils.chatcolors;

public enum ChatColorType {
    SOLID,
    BOLD,
    GRADIENT,
    RAINBOW;

    public static ChatColorType fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            return SOLID;
        }
        return switch (raw.toLowerCase()) {
            case "bold" -> BOLD;
            case "gradient" -> GRADIENT;
            case "rainbow" -> RAINBOW;
            default -> SOLID;
        };
    }
}
