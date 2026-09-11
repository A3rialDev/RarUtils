package net.rarsmp.rarutils.rewards;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public record RewardDefinition(
        String id,
        String category,
        RewardType type,
        Material material,
        String name,
        List<String> description,
        long target,
        long shardsReward,
        double moneyReward,
        List<String> commands
) {

    public static RewardDefinition fromConfig(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        RewardType type = RewardType.valueOf(section.getString("type", "PLAYTIME").toUpperCase(Locale.ROOT));
        ConfigurationSection rewards = section.getConfigurationSection("rewards");
        long shards = rewards != null ? rewards.getLong("shards", 0L) : 0L;
        double money = rewards != null ? rewards.getDouble("money", 0.0) : 0.0;
        List<String> commands = rewards != null ? rewards.getStringList("commands") : Collections.emptyList();
        return new RewardDefinition(
                id,
                section.getString("category", "playtime"),
                type,
                material,
                section.getString("name", id),
                section.getStringList("description"),
                section.getLong("target", 1L),
                shards,
                money,
                commands
        );
    }
}
