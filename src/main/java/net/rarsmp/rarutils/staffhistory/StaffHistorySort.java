package net.rarsmp.rarutils.staffhistory;

public enum StaffHistorySort {
    NEWEST,
    OLDEST;

    public StaffHistorySort toggle() {
        return this == NEWEST ? OLDEST : NEWEST;
    }

    public String displayName() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
