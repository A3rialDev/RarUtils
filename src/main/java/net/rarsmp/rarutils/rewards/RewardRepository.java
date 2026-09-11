package net.rarsmp.rarutils.rewards;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class RewardRepository {

    private final RarUtils plugin;
    private final Map<UUID, Set<String>> claimed = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerDailyRewardData> daily = new ConcurrentHashMap<>();
    private File dataFile;

    public RewardRepository(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        dataFile = new File(plugin.getDataFolder(), "rewards-data.yml");
        claimed.clear();
        daily.clear();
        if (!dataFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                claimed.put(uuid, new HashSet<>(config.getStringList(key + ".claimed")));
                int streak = config.getInt(key + ".daily.streak", 0);
                String lastClaim = config.getString(key + ".daily.last-claim", "");
                daily.put(uuid, new PlayerDailyRewardData(streak, lastClaim));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public Set<String> getClaimed(UUID uuid) {
        return claimed.computeIfAbsent(uuid, id -> new HashSet<>());
    }

    public boolean isClaimed(UUID uuid, String rewardId) {
        return getClaimed(uuid).contains(rewardId);
    }

    public void markClaimed(UUID uuid, String rewardId) {
        getClaimed(uuid).add(rewardId);
        scheduleSave();
    }

    public PlayerDailyRewardData getDaily(UUID uuid) {
        return daily.computeIfAbsent(uuid, id -> new PlayerDailyRewardData(0, ""));
    }

    public void saveDaily(UUID uuid, PlayerDailyRewardData data) {
        daily.put(uuid, data);
        scheduleSave();
    }

    private void scheduleSave() {
        plugin.getAsyncExecutor().debouncedSave("rewards-data", this::saveToFile);
    }

    private void saveToFile() {
        FileConfiguration config = new YamlConfiguration();
        Set<UUID> keys = new HashSet<>(claimed.keySet());
        keys.addAll(daily.keySet());
        for (UUID uuid : keys) {
            String path = uuid.toString();
            Set<String> playerClaimed = claimed.get(uuid);
            if (playerClaimed != null && !playerClaimed.isEmpty()) {
                config.set(path + ".claimed", List.copyOf(playerClaimed));
            }
            PlayerDailyRewardData dailyData = daily.get(uuid);
            if (dailyData != null && (dailyData.streak() > 0 || !dailyData.lastClaimDate().isBlank())) {
                config.set(path + ".daily.streak", dailyData.streak());
                config.set(path + ".daily.last-claim", dailyData.lastClaimDate());
            }
        }
        try {
            config.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save rewards-data.yml", ex);
        }
    }

    public void shutdown() {
        saveToFile();
    }
}
