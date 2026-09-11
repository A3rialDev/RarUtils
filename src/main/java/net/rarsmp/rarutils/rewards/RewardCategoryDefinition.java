package net.rarsmp.rarutils.rewards;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

public record RewardCategoryDefinition(
        String id,
        int slot,
        Material material,
        String name,
        String guiTitle,
        List<String> lore
) {

    public static RewardCategoryDefinition fromConfig(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        String defaultTitle = switch (id.toLowerCase()) {
            case "playtime" -> "Playtime";
            case "milestone" -> "Kill Milestones";
            default -> id;
        };
        return new RewardCategoryDefinition(
                id,
                section.getInt("slot", 13),
                material,
                section.getString("name", id),
                section.getString("gui-title", defaultTitle),
                section.getStringList("lore")
        );
    }
}
