package net.rarsmp.rarutils.team;

import java.util.Locale;

public enum TeamSort {
    NAME_A_TO_Z,
    NAME_Z_TO_A,
    ONLINE_FIRST;

    public static TeamSort[] guiOptions() {
        return new TeamSort[]{NAME_A_TO_Z, NAME_Z_TO_A, ONLINE_FIRST};
    }

    public TeamSort next() {
        TeamSort[] options = guiOptions();
        for (int i = 0; i < options.length; i++) {
            if (options[i] == this) {
                return options[(i + 1) % options.length];
            }
        }
        return options[0];
    }

    public String displayName() {
        return switch (this) {
            case NAME_A_TO_Z -> "Name A-Z";
            case NAME_Z_TO_A -> "Name Z-A";
            case ONLINE_FIRST -> "Online First";
        };
    }

    public String shortLabel() {
        return switch (this) {
            case NAME_A_TO_Z -> "A-Z";
            case NAME_Z_TO_A -> "Z-A";
            case ONLINE_FIRST -> "Online First";
        };
    }

    public String configKey() {
        return name().toLowerCase(Locale.ROOT);
    }
}
