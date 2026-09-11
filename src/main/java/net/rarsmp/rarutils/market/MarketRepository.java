package net.rarsmp.rarutils.market;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class MarketRepository {

    private final RarUtils plugin;
    private String storedDay = "";
    private final Map<UUID, Map<Integer, Integer>> purchases = new HashMap<>();

    MarketRepository(RarUtils plugin) {
        this.plugin = plugin;
    }

    void load() {
        purchases.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("market-purchases", "data/market-purchases.yml");
        storedDay = config.getString("day", "");
        var players = config.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String uuidKey : players.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidKey);
                var slots = players.getConfigurationSection(uuidKey);
                if (slots == null) {
                    continue;
                }
                Map<Integer, Integer> counts = new HashMap<>();
                for (String slotKey : slots.getKeys(false)) {
                    counts.put(Integer.parseInt(slotKey), slots.getInt(slotKey));
                }
                purchases.put(uuid, counts);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    void syncDay(String currentDay) {
        if (currentDay.equals(storedDay)) {
            return;
        }
        storedDay = currentDay;
        purchases.clear();
        save();
    }

    int count(UUID uuid, int slot) {
        Map<Integer, Integer> player = purchases.get(uuid);
        if (player == null) {
            return 0;
        }
        return player.getOrDefault(slot, 0);
    }

    void increment(UUID uuid, int slot) {
        purchases.computeIfAbsent(uuid, ignored -> new HashMap<>())
                .merge(slot, 1, Integer::sum);
        plugin.getAsyncExecutor().debouncedSave("market-purchases", this::save);
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("day", storedDay);
        for (Map.Entry<UUID, Map<Integer, Integer>> entry : purchases.entrySet()) {
            for (Map.Entry<Integer, Integer> slotEntry : entry.getValue().entrySet()) {
                yaml.set("players." + entry.getKey() + "." + slotEntry.getKey(), slotEntry.getValue());
            }
        }
        plugin.getYamlBlobStore().saveYamlSync("market-purchases", yaml);
    }
}
