package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.YamlBlobStore;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerStatsService {

    private static final String NAMESPACE = "player-stats";

    private final RarUtils plugin;
    private final Map<UUID, PlayerStats> cache = new ConcurrentHashMap<>();
    private final Map<UUID, Long> sessionStart = new ConcurrentHashMap<>();
    private LeaderboardCacheService leaderboardCache;

    public PlayerStatsService(RarUtils plugin) {
        this.plugin = plugin;
        this.leaderboardCache = new LeaderboardCacheService(plugin);
        loadAll();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickPlaytime, 20L * 60, 20L * 60);
    }

    public void loadPlayer(Player player) {
        boolean firstJoin = loadPlayerReturningFirstJoin(player);
        if (firstJoin) {
            sendJoinWelcome(player);
        }
    }

    private boolean loadPlayerReturningFirstJoin(Player player) {
        PlayerStats stats = getOrCreate(player.getUniqueId(), player.getName());
        boolean firstJoin = stats.firstJoinMillis() <= 0L;
        if (firstJoin) {
            stats.setFirstJoinMillis(System.currentTimeMillis());
            scheduleSave();
            invalidateLeaderboards();
        }
        sessionStart.put(player.getUniqueId(), System.currentTimeMillis());
        return firstJoin;
    }

    public int registeredPlayerCount() {
        return cache.size();
    }

    private void sendJoinWelcome(Player player) {
        org.bukkit.configuration.file.FileConfiguration config = plugin.getMessagesConfig();
        if (config == null || !config.getBoolean("join-welcome.enabled", true)) {
            return;
        }
        if (plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(player, "welcome-messages", true)) {
            return;
        }
        String prefix = net.rarsmp.rarutils.util.TextUtil.normalizePrefix(
                config.getString("join-welcome.prefix", "&#FF9500★ &#FF9500&lNEW"));
        String accent = config.getString("join-welcome.accent", "&#FF9500");
        String registered = String.format(java.util.Locale.US, "%,d", registeredPlayerCount());
        String body = config.getString("join-welcome.message",
                        "{prefix} &#888888▶ &fWelcome &#FFFFFF{player} &fto &#FF9500RarSMP! &#FF9500[#{registered}]")
                .replace("{prefix}", prefix)
                .replace("{accent}", accent)
                .replace("{player}", player.getName())
                .replace("{registered}", registered);
        net.kyori.adventure.text.Component message = net.rarsmp.rarutils.util.TextUtil.parse(body);
        if (config.getBoolean("join-welcome.broadcast", true)) {
            Bukkit.broadcast(message);
        } else {
            player.sendMessage(message);
        }
    }

    public void unloadPlayer(Player player) {
        flushSession(player.getUniqueId());
        save();
    }

    public PlayerStats getOrCreate(UUID uuid, String name) {
        PlayerStats stats = cache.computeIfAbsent(uuid, id -> new PlayerStats(id, name != null ? name : "Unknown"));
        if (name != null) {
            stats.setName(name);
        }
        return stats;
    }

    public PlayerStats get(UUID uuid) {
        return cache.get(uuid);
    }

    public int recordPlayerKill(Player killer) {
        PlayerStats stats = getOrCreate(killer.getUniqueId(), killer.getName());
        stats.addPlayerKill();
        int streak = stats.incrementKillstreak();
        scheduleSave();
        invalidateLeaderboards();
        return streak;
    }

    public void recordMobKill(Player killer) {
        getOrCreate(killer.getUniqueId(), killer.getName()).addMobKill();
        scheduleSave();
        invalidateLeaderboards();
    }

    public void recordDeath(Player victim) {
        PlayerStats stats = getOrCreate(victim.getUniqueId(), victim.getName());
        stats.addDeath();
        stats.resetKillstreak();
        scheduleSave();
        invalidateLeaderboards();
    }

    public void recordBlockBroken(Player player) {
        getOrCreate(player.getUniqueId(), player.getName()).addBlocksBroken();
        scheduleSave();
    }

    public List<PlayerStats> allStats() {
        return List.copyOf(cache.values());
    }

    public LeaderboardCacheService leaderboardCache() {
        return leaderboardCache;
    }

    public void invalidateLeaderboards() {
        if (leaderboardCache == null) {
            return;
        }
        LeaderboardRankAnnouncementService announcements = plugin.getLeaderboardRankAnnouncementService();
        if (announcements != null) {
            announcements.refreshAndAnnounce(leaderboardCache);
            return;
        }
        leaderboardCache.invalidate();
    }

    public List<PlayerStats> top(LeaderboardType type, int limit) {
        List<LeaderboardEntry> entries = leaderboardCache.entries(type);
        List<PlayerStats> result = new ArrayList<>();
        int count = Math.min(limit, entries.size());
        for (int i = 0; i < count; i++) {
            PlayerStats stats = cache.get(entries.get(i).uuid());
            if (stats != null) {
                result.add(stats);
            }
        }
        return result;
    }

    public long playtimeSeconds(UUID uuid) {
        PlayerStats stats = get(uuid);
        long total = stats != null ? stats.playtimeSeconds() : 0L;
        Long start = sessionStart.get(uuid);
        if (start != null) {
            total += Math.max(0L, (System.currentTimeMillis() - start) / 1000L);
        }
        return total;
    }

    public long playtimeMinutes(UUID uuid) {
        return playtimeSeconds(uuid) / 60L;
    }

    public String formatPlaytime(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return minutes + "m";
    }

    public String formatValue(LeaderboardType type, PlayerStats stats) {
        if (stats == null) {
            return "0";
        }
        int rank = leaderboardCache.rank(type, stats.uuid());
        LeaderboardEntry entry = rank > 0 ? leaderboardCache.entryAt(type, rank) : null;
        if (entry != null) {
            return entry.displayValue();
        }
        return switch (type) {
            case PLAYTIME -> formatPlaytime(stats.playtimeSeconds());
            case KDR -> String.format(java.util.Locale.ROOT, "%.2f", stats.killDeathRatio());
            case BALANCE -> plugin.getFeatureManager().isEnabled("economy")
                    ? (plugin.getEconomyService() != null
                    ? plugin.getEconomyService().format(plugin.getEconomyService().getBalance(stats.uuid()))
                    : "0")
                    : "";
            case SHARDS -> {
                var shards = plugin.getShardBalanceService();
                yield shards != null ? shards.format(shards.getBalance(stats.uuid())) : "0";
            }
            case PLAYER_KILLS -> String.valueOf(stats.playerKills());
            case DEATHS -> String.valueOf(stats.deaths());
            case MOB_KILLS -> String.valueOf(stats.mobKills());
            case MAX_KILLSTREAK -> String.valueOf(stats.maxKillstreak());
        };
    }

    public void shutdown() {
        cache.keySet().forEach(this::flushSession);
        saveSync();
    }

    private void tickPlaytime() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            Long start = sessionStart.get(uuid);
            if (start == null) {
                sessionStart.put(uuid, now);
                continue;
            }
            long elapsed = (now - start) / 1000L;
            if (elapsed > 0) {
                getOrCreate(uuid, player.getName()).addPlaytimeSeconds(elapsed);
                sessionStart.put(uuid, now);
            }
        }
        scheduleSave();
        if (plugin.getLeaderboardRankAnnouncementService() != null) {
            plugin.getLeaderboardRankAnnouncementService().scheduleRefresh();
        }
    }

    private void flushSession(UUID uuid) {
        Long start = sessionStart.remove(uuid);
        if (start == null) {
            return;
        }
        long elapsed = (System.currentTimeMillis() - start) / 1000L;
        if (elapsed > 0) {
            PlayerStats stats = cache.get(uuid);
            if (stats != null) {
                stats.addPlaytimeSeconds(elapsed);
            }
        }
    }

    private void scheduleSave() {
        plugin.getAsyncExecutor().debouncedSave("player-stats-save", this::saveSync);
    }

    private void saveSync() {
        YamlBlobStore store = plugin.getYamlBlobStore();
        if (store == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (PlayerStats stats : cache.values()) {
            String path = stats.uuid().toString();
            yaml.set(path + ".name", stats.name());
            yaml.set(path + ".player-kills", stats.playerKills());
            yaml.set(path + ".mob-kills", stats.mobKills());
            yaml.set(path + ".deaths", stats.deaths());
            yaml.set(path + ".current-killstreak", stats.currentKillstreak());
            yaml.set(path + ".max-killstreak", stats.maxKillstreak());
            yaml.set(path + ".playtime-seconds", stats.playtimeSeconds());
            yaml.set(path + ".blocks-broken", stats.blocksBroken());
            yaml.set(path + ".fish-caught", stats.fishCaught());
            yaml.set(path + ".first-join", stats.firstJoinMillis());
        }
        store.saveYamlSync(NAMESPACE, yaml);
    }

    private void save() {
        scheduleSave();
    }

    private void loadAll() {
        YamlBlobStore store = plugin.getYamlBlobStore();
        if (store == null) {
            return;
        }
        YamlConfiguration yaml = store.loadYaml(NAMESPACE, "data/player-stats.yml");
        for (String key : yaml.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection section = yaml.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                cache.put(uuid, PlayerStats.fromStored(
                        uuid,
                        section.getString("name", "Unknown"),
                        section.getInt("player-kills", 0),
                        section.getInt("mob-kills", 0),
                        section.getInt("deaths", 0),
                        section.getInt("current-killstreak", 0),
                        section.getInt("max-killstreak", 0),
                        section.getLong("playtime-seconds", 0),
                        section.getLong("blocks-broken", 0),
                        section.getLong("fish-caught", 0),
                        section.getLong("first-join", 0L)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

}
