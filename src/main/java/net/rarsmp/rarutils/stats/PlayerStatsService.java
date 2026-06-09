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

    public PlayerStatsService(RarUtils plugin) {
        this.plugin = plugin;
        loadAll();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tickPlaytime, 20L * 60, 20L * 60);
    }

    public void loadPlayer(Player player) {
        getOrCreate(player.getUniqueId(), player.getName());
        sessionStart.put(player.getUniqueId(), System.currentTimeMillis());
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

    public void recordPlayerKill(Player killer) {
        getOrCreate(killer.getUniqueId(), killer.getName()).addPlayerKill();
        scheduleSave();
    }

    public void recordMobKill(Player killer) {
        getOrCreate(killer.getUniqueId(), killer.getName()).addMobKill();
        scheduleSave();
    }

    public void recordDeath(Player victim) {
        getOrCreate(victim.getUniqueId(), victim.getName()).addDeath();
        scheduleSave();
    }

    public void recordBlockBroken(Player player) {
        getOrCreate(player.getUniqueId(), player.getName()).addBlocksBroken();
        scheduleSave();
    }

    public List<PlayerStats> top(LeaderboardType type, int limit) {
        List<PlayerStats> all = new ArrayList<>(cache.values());
        all.sort(type.comparator());
        if (all.size() <= limit) {
            return all;
        }
        return all.subList(0, limit);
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
        return switch (type) {
            case PLAYTIME -> formatPlaytime(stats.playtimeSeconds());
            default -> String.valueOf(type.value(stats));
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
            yaml.set(path + ".playtime-seconds", stats.playtimeSeconds());
            yaml.set(path + ".blocks-broken", stats.blocksBroken());
            yaml.set(path + ".fish-caught", stats.fishCaught());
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
                        section.getLong("playtime-seconds", 0),
                        section.getLong("blocks-broken", 0),
                        section.getLong("fish-caught", 0)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

}
