package net.rarsmp.rarutils.quests;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

public record QuestCategoryDefinition(
        String id,
        int slot,
        Material material,
        String name,
        List<String> lore
) {

    public static QuestCategoryDefinition fromConfig(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        Material material = Material.matchMaterial(section.getString("material", "BOOK"));
        if (material == null) {
            material = Material.BOOK;
        }
        return new QuestCategoryDefinition(
                id,
                section.getInt("slot", 13),
                material,
                section.getString("name", id),
                section.getStringList("lore")
        );
    }
}
