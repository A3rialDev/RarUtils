package net.rarsmp.rarutils.stats;

import java.util.UUID;

public record LeaderboardEntry(UUID uuid, String name, double sortValue, String displayValue) {
}
