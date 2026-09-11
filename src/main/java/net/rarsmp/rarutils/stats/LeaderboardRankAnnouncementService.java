package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class LeaderboardRankAnnouncementService {

    private record RankSnapshot(String name, int rank) {
    }

    private final RarUtils plugin;
    private volatile boolean seeded;

    public LeaderboardRankAnnouncementService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void scheduleRefresh() {
        if (!plugin.isEnabled()) {
            return;
        }
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null) {
            return;
        }
        plugin.getAsyncExecutor().debouncedSave("leaderboard-ranks", () ->
                plugin.getAsyncExecutor().sync(() -> refreshAndAnnounce(statsService.leaderboardCache())));
    }

    public void seed(LeaderboardCacheService cache) {
        if (cache == null) {
            return;
        }
        for (LeaderboardType type : LeaderboardType.values()) {
            cache.entries(type);
        }
        seeded = true;
    }

    public void refreshAndAnnounce(LeaderboardCacheService cache) {
        if (cache == null) {
            return;
        }
        FileConfiguration config = plugin.getLeaderboardsConfig();
        if (config == null || !config.getBoolean("rank-announcements.enabled", true)) {
            cache.invalidate();
            return;
        }

        int trackTop = trackTop();
        Map<LeaderboardType, Map<UUID, RankSnapshot>> before = snapshotAll(cache, trackTop);

        cache.invalidate();

        Map<LeaderboardType, Map<UUID, RankSnapshot>> after = snapshotAll(cache, trackTop);

        if (!seeded) {
            seeded = true;
            return;
        }

        for (LeaderboardType type : LeaderboardType.values()) {
            compareAndAnnounce(type, before.get(type), after.get(type), trackTop, config);
        }
    }

    private int trackTop() {
        FileConfiguration config = plugin.getLeaderboardsConfig();
        if (config == null) {
            return 5;
        }
        return Math.max(1, config.getInt("rank-announcements.track-top", 5));
    }

    private void compareAndAnnounce(
            LeaderboardType type,
            Map<UUID, RankSnapshot> before,
            Map<UUID, RankSnapshot> after,
            int trackTop,
            FileConfiguration config
    ) {
        Set<UUID> affected = new HashSet<>();
        affected.addAll(before.keySet());
        affected.addAll(after.keySet());

        for (UUID uuid : affected) {
            RankSnapshot oldSnapshot = before.get(uuid);
            RankSnapshot newSnapshot = after.get(uuid);
            int oldRank = oldSnapshot != null ? oldSnapshot.rank() : -1;
            int newRank = newSnapshot != null ? newSnapshot.rank() : -1;
            if (!isRankUpgrade(oldRank, newRank, trackTop)) {
                continue;
            }

            String playerName = newSnapshot != null ? newSnapshot.name()
                    : (oldSnapshot != null ? oldSnapshot.name() : "Unknown");

            if (oldRank < 0) {
                broadcast(config, "entered-top", type, playerName, oldRank, newRank, trackTop);
            } else {
                broadcast(config, "promoted", type, playerName, oldRank, newRank, trackTop);
            }
        }
    }

    /** True only when a player moves up the board (lower rank number), never on demotion. */
    private static boolean isRankUpgrade(int oldRank, int newRank, int trackTop) {
        if (newRank <= 0 || newRank > trackTop) {
            return false;
        }
        if (oldRank > 0 && newRank >= oldRank) {
            return false;
        }
        return oldRank < 0 || newRank < oldRank;
    }

    private void broadcast(
            FileConfiguration config,
            String messageKey,
            LeaderboardType type,
            String playerName,
            int oldRank,
            int newRank,
            int trackTop
    ) {
        String category = type.loreLabel();
        String[] replacements = {
                "{player}", playerName,
                "{category}", category,
                "{old_rank}", formatRank(oldRank),
                "{new_rank}", formatRank(newRank),
                "{top}", String.valueOf(trackTop)
        };

        for (Player online : Bukkit.getOnlinePlayers()) {
            MessageUtil.sendFeature(online, config, messageKey, replacements);
        }
    }

    private Map<LeaderboardType, Map<UUID, RankSnapshot>> snapshotAll(LeaderboardCacheService cache, int trackTop) {
        Map<LeaderboardType, Map<UUID, RankSnapshot>> snapshots = new EnumMap<>(LeaderboardType.class);
        for (LeaderboardType type : LeaderboardType.values()) {
            snapshots.put(type, captureTop(cache, type, trackTop));
        }
        return snapshots;
    }

    private Map<UUID, RankSnapshot> captureTop(LeaderboardCacheService cache, LeaderboardType type, int trackTop) {
        return captureTopFromEntries(cache.entries(type), trackTop);
    }

    private Map<UUID, RankSnapshot> captureTopFromEntries(List<LeaderboardEntry> entries, int trackTop) {
        Map<UUID, RankSnapshot> map = new LinkedHashMap<>();
        int limit = Math.min(trackTop, entries.size());
        for (int i = 0; i < limit; i++) {
            LeaderboardEntry entry = entries.get(i);
            map.put(entry.uuid(), new RankSnapshot(entry.name(), i + 1));
        }
        return map;
    }

    private static String formatRank(int rank) {
        if (rank <= 0) {
            return "&#888888Unranked";
        }
        return "&#FFD700#" + rank;
    }
}
