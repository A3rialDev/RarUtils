package net.rarsmp.rarutils.punish;

public enum PunishHistorySort {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    ACTIVE_FIRST("Active first");

    private final String label;

    PunishHistorySort(String label) {
        this.label = label;
    }

    public static PunishHistorySort[] guiOptions() {
        return values();
    }

    public String label() {
        return label;
    }

    public String shortLabel() {
        return switch (this) {
            case NEWEST -> "Newest";
            case OLDEST -> "Oldest";
            case ACTIVE_FIRST -> "Active First";
        };
    }

    public PunishHistorySort next() {
        return switch (this) {
            case NEWEST -> OLDEST;
            case OLDEST -> ACTIVE_FIRST;
            case ACTIVE_FIRST -> NEWEST;
        };
    }
}
