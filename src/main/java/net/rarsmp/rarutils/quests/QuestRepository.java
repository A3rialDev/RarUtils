package net.rarsmp.rarutils.quests;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class QuestRepository {

    public record SlotAssignment(String questId, long completedAt) {
        public static SlotAssignment fresh(String questId) {
            return new SlotAssignment(questId, 0L);
        }
    }

    public record PlayerQuestData(
            String activeQuestId,
            int activeSlotIndex,
            int progress,
            long activeSince,
            Map<Integer, SlotAssignment> slots
    ) {
        public static PlayerQuestData empty() {
            return new PlayerQuestData("", -1, 0, 0L, new HashMap<>());
        }
    }

    private final RarUtils plugin;
    private final Map<UUID, PlayerQuestData> cache = new ConcurrentHashMap<>();
    private File dataFile;

    public QuestRepository(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        dataFile = new File(plugin.getDataFolder(), "quests-data.yml");
        cache.clear();
        if (!dataFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String active = config.getString(key + ".active", "");
                int activeSlot = config.getInt(key + ".active-slot", -1);
                int progress = config.getInt(key + ".progress", 0);
                long since = config.getLong(key + ".active-since", 0L);
                Map<Integer, SlotAssignment> slots = new HashMap<>();
                var slotsSection = config.getConfigurationSection(key + ".slots");
                if (slotsSection != null) {
                    for (String slotKey : slotsSection.getKeys(false)) {
                        try {
                            int slotIndex = Integer.parseInt(slotKey);
                            String questId = slotsSection.getString(slotKey + ".quest", "");
                            long completedAt = slotsSection.getLong(slotKey + ".completed-at", 0L);
                            if (!questId.isBlank()) {
                                slots.put(slotIndex, new SlotAssignment(questId, completedAt));
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                cache.put(uuid, new PlayerQuestData(active, activeSlot, progress, since, slots));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public PlayerQuestData get(UUID uuid) {
        return cache.getOrDefault(uuid, PlayerQuestData.empty());
    }

    public void save(UUID uuid, PlayerQuestData data) {
        cache.put(uuid, data);
        scheduleSave();
    }

    private void scheduleSave() {
        plugin.getAsyncExecutor().debouncedSave("quests-data", this::saveToFile);
    }

    private void saveToFile() {
        FileConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerQuestData> entry : cache.entrySet()) {
            String base = entry.getKey().toString() + ".";
            PlayerQuestData data = entry.getValue();
            config.set(base + "active", data.activeQuestId());
            config.set(base + "active-slot", data.activeSlotIndex());
            config.set(base + "progress", data.progress());
            config.set(base + "active-since", data.activeSince());
            for (Map.Entry<Integer, SlotAssignment> slot : data.slots().entrySet()) {
                String slotBase = base + "slots." + slot.getKey() + ".";
                config.set(slotBase + "quest", slot.getValue().questId());
                config.set(slotBase + "completed-at", slot.getValue().completedAt());
            }
        }
        try {
            config.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save quests-data.yml", ex);
        }
    }

    public void shutdown() {
        saveToFile();
    }
}
