package net.rarsmp.rarutils.freemoney;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FreeMoneyService {

    private final RarUtils plugin;
    private final Set<UUID> claimed = ConcurrentHashMap.newKeySet();

    public FreeMoneyService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        claimed.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("free-money", "data/free-money.yml");
        for (String key : config.getStringList("claimed")) {
            try {
                claimed.add(UUID.fromString(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public boolean hasClaimed(UUID uuid) {
        return claimed.contains(uuid);
    }

    public void markClaimed(UUID uuid) {
        claimed.add(uuid);
        plugin.getAsyncExecutor().debouncedSave("free-money", this::save);
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("claimed", claimed.stream().map(UUID::toString).sorted().toList());
        plugin.getYamlBlobStore().saveYamlSync("free-money", yaml);
    }

    public long rewardShards() {
        return Math.max(0L, plugin.getFreeMoneyConfig().getLong("reward-shards", 500L));
    }
}
