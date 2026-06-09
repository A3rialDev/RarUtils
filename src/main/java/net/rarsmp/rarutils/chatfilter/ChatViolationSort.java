package net.rarsmp.rarutils.chatfilter;

public enum ChatViolationSort {
    NEWEST,
    OLDEST;

    public ChatViolationSort toggle() {
        return this == NEWEST ? OLDEST : NEWEST;
    }

    public String displayName() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
