package net.rarsmp.rarutils.duel;

import java.util.Comparator;

public enum DuelSpectateSort {
    NEWEST(Comparator.comparingLong(DuelSpectatorService.SpectateMatch::startedAt).reversed()),
    OLDEST(Comparator.comparingLong(DuelSpectatorService.SpectateMatch::startedAt)),
    NAME_A_Z(Comparator.comparing(match -> match.winnerName().toLowerCase()));

    private final Comparator<DuelSpectatorService.SpectateMatch> comparator;

    DuelSpectateSort(Comparator<DuelSpectatorService.SpectateMatch> comparator) {
        this.comparator = comparator;
    }

    public Comparator<DuelSpectatorService.SpectateMatch> comparator() {
        return comparator;
    }

    public DuelSpectateSort next() {
        DuelSpectateSort[] options = guiOptions();
        for (int i = 0; i < options.length; i++) {
            if (options[i] == this) {
                return options[(i + 1) % options.length];
            }
        }
        return options[0];
    }

    public String label() {
        return switch (this) {
            case NEWEST -> "Newest";
            case OLDEST -> "Oldest";
            case NAME_A_Z -> "Name A-Z";
        };
    }

    public String shortLabel() {
        return label();
    }

    public static DuelSpectateSort[] guiOptions() {
        return values();
    }
}
