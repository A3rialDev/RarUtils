package net.rarsmp.rarutils.rtp;

public enum RtpTargetWorld {
    OVERWORLD,
    NETHER,
    END,
    SPAWN;

    public String configKey() {
        return name().toLowerCase();
    }

    public String prettyName() {
        return switch (this) {
            case NETHER -> "Nether";
            case END -> "End";
            case SPAWN -> "Spawn";
            case OVERWORLD -> "Overworld";
        };
    }
}
