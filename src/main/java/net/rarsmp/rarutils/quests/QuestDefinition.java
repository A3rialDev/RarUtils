package net.rarsmp.rarutils.quests;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public record QuestDefinition(
        String id,
        QuestTier tier,
        QuestType type,
        Material material,
        String name,
        List<String> description,
        int target,
        EntityType entityType,
        Set<Material> blockTypes,
        String worldName,
        long shardsReward,
        double moneyReward,
        List<String> commands
) {

    public static QuestDefinition fromConfig(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        QuestTier tier = QuestTier.fromConfig(section.getString("tier", "easy"));
        QuestType type = QuestType.valueOf(section.getString("type", "KILL").toUpperCase(Locale.ROOT));
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        EntityType entityType = null;
        String entityRaw = section.getString("entity");
        if (entityRaw != null && !entityRaw.isBlank()) {
            try {
                entityType = EntityType.valueOf(entityRaw.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        Set<Material> blocks = section.getStringList("blocks").stream()
                .map(Material::matchMaterial)
                .filter(mat -> mat != null && mat != Material.AIR)
                .collect(Collectors.toSet());
        ConfigurationSection rewards = section.getConfigurationSection("rewards");
        long shards = rewards != null ? rewards.getLong("shards", 0L) : 0L;
        double money = rewards != null ? rewards.getDouble("money", 0.0) : 0.0;
        List<String> commands = rewards != null
                ? rewards.getStringList("commands")
                : Collections.emptyList();
        return new QuestDefinition(
                id,
                tier,
                type,
                material,
                section.getString("name", id),
                section.getStringList("description"),
                section.getInt("target", 1),
                entityType,
                blocks,
                section.getString("world", ""),
                shards,
                money,
                commands
        );
    }
}
