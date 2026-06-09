package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class ShardBalanceService {

    private final RarUtils plugin;
    private final Map<UUID, Long> balances = new ConcurrentHashMap<>();
    private File storageFile;

    public ShardBalanceService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        balances.clear();
        storageFile = new File(plugin.getDataFolder(), "data/shard-balances.yml");
        if (!storageFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(storageFile);
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                balances.put(uuid, Math.max(0L, config.getLong(key, 0L)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "data/shard-balances.yml");
        }
        FileConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, Long> entry : balances.entrySet()) {
            config.set(entry.getKey().toString(), entry.getValue());
        }
        try {
            storageFile.getParentFile().mkdirs();
            config.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save shard balances", exception);
        }
    }

    public long getBalance(UUID uuid) {
        return balances.getOrDefault(uuid, 0L);
    }

    public long getBalance(Player player) {
        return getBalance(player.getUniqueId());
    }

    public long addShards(UUID uuid, long amount) {
        if (amount <= 0) {
            return getBalance(uuid);
        }
        long updated = getBalance(uuid) + amount;
        balances.put(uuid, updated);
        saveAsync();
        return updated;
    }

    public boolean removeShards(UUID uuid, long amount) {
        if (amount <= 0) {
            return true;
        }
        long current = getBalance(uuid);
        if (current < amount) {
            return false;
        }
        balances.put(uuid, current - amount);
        saveAsync();
        return true;
    }

    private void saveAsync() {
        plugin.getAsyncExecutor().debouncedSave("shard-balances", this::save);
    }
}
