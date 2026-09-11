package net.rarsmp.rarutils.quests;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class QuestRegistry {

    private final RarUtils plugin;
    private Map<String, QuestDefinition> pool = Map.of();
    private List<Integer> listSlots = List.of();

    public QuestRegistry(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        FileConfiguration config = plugin.getQuestsConfig();
        Map<String, QuestDefinition> loaded = new LinkedHashMap<>();
        ConfigurationSection poolSection = config.getConfigurationSection("pool");
        if (poolSection != null) {
            for (String key : poolSection.getKeys(false)) {
                QuestDefinition quest = QuestDefinition.fromConfig(key, poolSection.getConfigurationSection(key));
                if (quest != null) {
                    loaded.put(key, quest);
                }
            }
        }

        List<Integer> slots = config.getIntegerList("gui.list-slots");
        if (slots.isEmpty()) {
            slots = List.of(
                    10, 11, 12, 13, 14, 15, 16,
                    19, 20, 21, 22, 23, 24, 25,
                    28, 29, 30, 31, 32, 33, 34,
                    37, 38, 39, 40, 41, 42, 43);
        }

        pool = Collections.unmodifiableMap(loaded);
        listSlots = List.copyOf(slots);
    }

    public QuestDefinition quest(String id) {
        return pool.get(id);
    }

    public Map<String, QuestDefinition> pool() {
        return pool;
    }

    public List<Integer> listSlots() {
        return listSlots;
    }

    public int slotsPerPage() {
        return listSlots.size();
    }

    public int assignedSlotCount() {
        int configured = plugin.getQuestsConfig().getInt("settings.assigned-slots", 0);
        if (configured > 0) {
            return configured;
        }
        return listSlots.size() * Math.max(1, plugin.getQuestsConfig().getInt("settings.pages", 2));
    }

    public long refreshMillis() {
        return plugin.getQuestsConfig().getLong("settings.refresh-hours", 24L) * 3_600_000L;
    }

    public QuestDefinition randomQuest(List<String> excludeIds) {
        if (pool.isEmpty()) {
            return null;
        }
        List<QuestDefinition> candidates = new ArrayList<>();
        for (QuestDefinition quest : pool.values()) {
            if (excludeIds != null && excludeIds.contains(quest.id())) {
                continue;
            }
            candidates.add(quest);
        }
        if (candidates.isEmpty()) {
            candidates.addAll(pool.values());
        }

        List<QuestDefinition> weighted = new ArrayList<>();
        for (QuestDefinition quest : candidates) {
            int weight = switch (quest.tier()) {
                case EASY -> 4;
                case MID -> 3;
                case HARD -> 2;
                case IMPOSSIBLE -> 1;
            };
            for (int i = 0; i < weight; i++) {
                weighted.add(quest);
            }
        }
        return weighted.get(ThreadLocalRandom.current().nextInt(weighted.size()));
    }
}
