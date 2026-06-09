package net.rarsmp.rarutils.crossserver;

public enum BorderDirection {
    NORTH,
    SOUTH,
    EAST,
    WEST;

    public BorderDirection opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case EAST -> WEST;
            case WEST -> EAST;
        };
    }
}
