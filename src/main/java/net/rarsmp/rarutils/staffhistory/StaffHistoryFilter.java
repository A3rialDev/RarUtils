package net.rarsmp.rarutils.staffhistory;

public enum StaffHistoryFilter {
    ALL,
    GAMEMODE,
    TELEPORT,
    CREATIVE,
    SPECTATOR,
    WORLD,
    EVENTS;

    public StaffHistoryFilter next() {
        StaffHistoryFilter[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public boolean matches(StaffHistoryEntry entry) {
        return switch (this) {
            case ALL -> true;
            case GAMEMODE -> entry.type() == StaffHistoryType.GAMEMODE;
            case TELEPORT -> entry.type() == StaffHistoryType.TELEPORT;
            case CREATIVE -> entry.type() == StaffHistoryType.CREATIVE;
            case SPECTATOR -> entry.type() == StaffHistoryType.SPECTATOR;
            case WORLD -> entry.type() == StaffHistoryType.WORLD_CHANGE;
            case EVENTS -> entry.type() == StaffHistoryType.EVENT;
        };
    }

    public String displayName() {
        return switch (this) {
            case EVENTS -> "Events";
            default -> name().charAt(0) + name().substring(1).toLowerCase();
        };
    }
}
