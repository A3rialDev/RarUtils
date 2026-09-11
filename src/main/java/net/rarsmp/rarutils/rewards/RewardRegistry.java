package net.rarsmp.rarutils.rewards;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RewardRegistry {

    private final RarUtils plugin;
    private Map<String, RewardCategoryDefinition> categories = Map.of();
    private Map<String, RewardDefinition> rewards = Map.of();
    private List<Integer> listSlots = List.of();

    public RewardRegistry(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        FileConfiguration config = plugin.getRewardsConfig();
        Map<String, RewardCategoryDefinition> loadedCategories = new LinkedHashMap<>();
        ConfigurationSection categoriesSection = config.getConfigurationSection("categories");
        if (categoriesSection != null) {
            for (String key : categoriesSection.getKeys(false)) {
                RewardCategoryDefinition category = RewardCategoryDefinition.fromConfig(key, categoriesSection.getConfigurationSection(key));
                if (category != null) {
                    loadedCategories.put(key, category);
                }
            }
        }

        Map<String, RewardDefinition> loadedRewards = new LinkedHashMap<>();
        ConfigurationSection rewardsSection = config.getConfigurationSection("rewards");
        if (rewardsSection != null) {
            for (String key : rewardsSection.getKeys(false)) {
                RewardDefinition reward = RewardDefinition.fromConfig(key, rewardsSection.getConfigurationSection(key));
                if (reward != null) {
                    loadedRewards.put(key, reward);
                }
            }
        }

        List<Integer> slots = config.getIntegerList("gui.category.list-slots");
        if (slots.isEmpty()) {
            slots = List.of(
                    10, 11, 12, 13, 14, 15, 16,
                    19, 20, 21, 22, 23, 24, 25,
                    28, 29, 30, 31, 32, 33, 34,
                    37, 38, 39, 40, 41, 42, 43);
        }

        categories = Collections.unmodifiableMap(loadedCategories);
        rewards = Collections.unmodifiableMap(loadedRewards);
        listSlots = List.copyOf(slots);
    }

    public Map<String, RewardCategoryDefinition> categories() {
        return categories;
    }

    public RewardCategoryDefinition category(String id) {
        return categories.get(id);
    }

    public RewardDefinition reward(String id) {
        return rewards.get(id);
    }

    public List<RewardDefinition> rewardsForCategory(String categoryId) {
        List<RewardDefinition> out = new ArrayList<>();
        for (RewardDefinition reward : rewards.values()) {
            if (reward.category().equalsIgnoreCase(categoryId)) {
                out.add(reward);
            }
        }
        return out;
    }

    public List<Integer> listSlots() {
        return listSlots;
    }

    public int slotsPerPage() {
        return listSlots.size();
    }
}
