package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LeaderboardCacheService {

    private final RarUtils plugin;
    private final Map<LeaderboardType, List<LeaderboardEntry>> cache = new ConcurrentHashMap<>();
    private final Map<LeaderboardType, Map<UUID, Integer>> rankIndex = new ConcurrentHashMap<>();
    private volatile long lastBuiltAt;

    public LeaderboardCacheService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void invalidate() {
        cache.clear();
        rankIndex.clear();
    }

    public List<LeaderboardEntry> entries(LeaderboardType type) {
        return cache.computeIfAbsent(type, this::build);
    }

    public List<LeaderboardEntry> search(LeaderboardType type, String query) {
        List<LeaderboardEntry> all = entries(type);
        if (query == null || query.isBlank()) {
            return all;
        }
        String needle = query.toLowerCase(Locale.ROOT);
        List<LeaderboardEntry> filtered = new ArrayList<>();
        for (LeaderboardEntry entry : all) {
            if (entry.name().toLowerCase(Locale.ROOT).contains(needle)) {
                filtered.add(entry);
            }
        }
        return filtered;
    }

    public int rank(LeaderboardType type, UUID uuid) {
        rankIndex.computeIfAbsent(type, ignored -> buildRankMap(type));
        return rankIndex.getOrDefault(type, Map.of()).getOrDefault(uuid, -1);
    }

    public LeaderboardEntry entryAt(LeaderboardType type, int rank) {
        if (rank < 1) {
            return null;
        }
        List<LeaderboardEntry> list = entries(type);
        if (rank > list.size()) {
            return null;
        }
        return list.get(rank - 1);
    }

    private Map<UUID, Integer> buildRankMap(LeaderboardType type) {
        Map<UUID, Integer> map = new ConcurrentHashMap<>();
        List<LeaderboardEntry> list = entries(type);
        for (int i = 0; i < list.size(); i++) {
            map.put(list.get(i).uuid(), i + 1);
        }
        return map;
    }

    private List<LeaderboardEntry> build(LeaderboardType type) {
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null) {
            return List.of();
        }
        List<LeaderboardEntry> built = switch (type) {
            case PLAYER_KILLS -> fromStats(type, statsService, Comparator.comparingInt(PlayerStats::playerKills).reversed(),
                    stats -> stats.playerKills(), stats -> String.valueOf(stats.playerKills()));
            case DEATHS -> fromStats(type, statsService, Comparator.comparingInt(PlayerStats::deaths).reversed(),
                    stats -> stats.deaths(), stats -> String.valueOf(stats.deaths()));
            case MOB_KILLS -> fromStats(type, statsService, Comparator.comparingInt(PlayerStats::mobKills).reversed(),
                    stats -> stats.mobKills(), stats -> String.valueOf(stats.mobKills()));
            case PLAYTIME -> fromStats(type, statsService, Comparator.comparingLong(PlayerStats::playtimeSeconds).reversed(),
                    stats -> stats.playtimeSeconds(),
                    stats -> statsService.formatPlaytime(stats.playtimeSeconds()));
            case KDR -> fromStats(type, statsService, Comparator.comparingDouble(PlayerStats::killDeathRatio).reversed(),
                    PlayerStats::killDeathRatio,
                    stats -> String.format(Locale.ROOT, "%.2f", stats.killDeathRatio()));
            case MAX_KILLSTREAK -> fromStats(type, statsService,
                    Comparator.comparingInt(PlayerStats::maxKillstreak).reversed(),
                    stats -> stats.maxKillstreak(),
                    stats -> String.valueOf(stats.maxKillstreak()));
            case BALANCE -> plugin.getFeatureManager().isEnabled("economy")
                    ? fromBalances(statsService)
                    : List.of();
            case SHARDS -> fromShards(statsService);
        };
        lastBuiltAt = System.currentTimeMillis();
        rankIndex.remove(type);
        return List.copyOf(built);
    }

    private List<LeaderboardEntry> fromStats(
            LeaderboardType type,
            PlayerStatsService statsService,
            Comparator<PlayerStats> comparator,
            ToDoubleFunction<PlayerStats> sortValue,
            Function<PlayerStats, String> display
    ) {
        List<PlayerStats> all = new ArrayList<>(statsService.allStats());
        all.sort(comparator);
        List<LeaderboardEntry> entries = new ArrayList<>(all.size());
        for (PlayerStats stats : all) {
            double value = sortValue.applyAsDouble(stats);
            if (value <= 0.0) {
                continue;
            }
            entries.add(new LeaderboardEntry(
                    stats.uuid(),
                    stats.name(),
                    value,
                    display.apply(stats)));
        }
        return entries;
    }

    private List<LeaderboardEntry> fromBalances(PlayerStatsService statsService) {
        EconomyService economy = plugin.getEconomyService();
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (PlayerStats stats : statsService.allStats()) {
            double balance = economy != null ? economy.getBalance(stats.uuid()) : 0.0;
            if (balance <= 0.0) {
                continue;
            }
            String formatted = economy != null ? economy.format(balance) : String.valueOf(balance);
            entries.add(new LeaderboardEntry(stats.uuid(), stats.name(), balance, formatted));
        }
        entries.sort(Comparator.comparingDouble(LeaderboardEntry::sortValue).reversed());
        return entries;
    }

    private List<LeaderboardEntry> fromShards(PlayerStatsService statsService) {
        ShardBalanceService shards = plugin.getShardBalanceService();
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (PlayerStats stats : statsService.allStats()) {
            long balance = shards != null ? shards.getBalance(stats.uuid()) : 0L;
            if (balance <= 0L) {
                continue;
            }
            String formatted = shards != null ? shards.format(balance) : String.valueOf(balance);
            entries.add(new LeaderboardEntry(stats.uuid(), stats.name(), balance, formatted));
        }
        entries.sort(Comparator.comparingDouble(LeaderboardEntry::sortValue).reversed());
        return entries;
    }

    public long lastBuiltAt() {
        return lastBuiltAt;
    }
}
