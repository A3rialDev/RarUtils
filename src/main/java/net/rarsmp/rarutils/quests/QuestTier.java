package net.rarsmp.rarutils.quests;

public enum QuestTier {
    EASY,
    MID,
    HARD,
    IMPOSSIBLE;

    public static QuestTier fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            return EASY;
        }
        return switch (raw.toLowerCase()) {
            case "medium", "mid" -> MID;
            case "hard" -> HARD;
            case "impossible" -> IMPOSSIBLE;
            default -> EASY;
        };
    }

    public String displayName() {
        return switch (this) {
            case EASY -> "&#55FF55Easy";
            case MID -> "&#FFFF00Mid";
            case HARD -> "&#FF8800Hard";
            case IMPOSSIBLE -> "&#FF5555Impossible";
        };
    }
}
