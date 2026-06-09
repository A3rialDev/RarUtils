package net.rarsmp.rarutils.economy;

public enum WorthSort {
    NAME_A_TO_Z("Name A-Z"),
    NAME_Z_TO_A("Name Z-A"),
    PRICE_LOW_TO_HIGH("Price low-high"),
    PRICE_HIGH_TO_LOW("Price high-low");

    private final String label;

    WorthSort(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public WorthSort next() {
        WorthSort[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
