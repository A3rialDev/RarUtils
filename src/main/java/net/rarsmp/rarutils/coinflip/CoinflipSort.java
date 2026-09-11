package net.rarsmp.rarutils.coinflip;

import java.util.Comparator;

public enum CoinflipSort {
    CHEAPEST(Comparator.comparingDouble(CoinflipEntry::amount)),
    PRICIEST(Comparator.comparingDouble(CoinflipEntry::amount).reversed()),
    NEWEST(Comparator.comparingLong(CoinflipEntry::createdAt).reversed()),
    OLDEST(Comparator.comparingLong(CoinflipEntry::createdAt));

    private final Comparator<CoinflipEntry> comparator;

    CoinflipSort(Comparator<CoinflipEntry> comparator) {
        this.comparator = comparator;
    }

    public Comparator<CoinflipEntry> comparator() {
        return comparator;
    }

    public CoinflipSort next() {
        CoinflipSort[] options = guiOptions();
        for (int i = 0; i < options.length; i++) {
            if (options[i] == this) {
                return options[(i + 1) % options.length];
            }
        }
        return options[0];
    }

    public String label() {
        return switch (this) {
            case CHEAPEST -> "Cheapest";
            case PRICIEST -> "Priciest";
            case NEWEST -> "Newest";
            case OLDEST -> "Oldest";
        };
    }

    public String verticalLabel() {
        return switch (this) {
            case NEWEST -> "Newest to oldest";
            case OLDEST -> "Oldest to newest";
            case CHEAPEST -> "Cheapest to priciest";
            case PRICIEST -> "Priciest to cheapest";
        };
    }

    public String shortLabel() {
        return label();
    }

    public static CoinflipSort[] guiOptions() {
        return verticalOrder();
    }

    public String triangle() {
        return switch (this) {
            case NEWEST, PRICIEST -> "▼";
            case OLDEST, CHEAPEST -> "▲";
        };
    }

    public static CoinflipSort[] verticalOrder() {
        return new CoinflipSort[]{CHEAPEST, NEWEST, OLDEST, PRICIEST};
    }
}
