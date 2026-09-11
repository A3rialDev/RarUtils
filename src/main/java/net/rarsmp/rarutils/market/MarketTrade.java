package net.rarsmp.rarutils.market;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

public record MarketTrade(
        int slot,
        Material displayMaterial,
        String displayName,
        List<String> loreTemplate,
        Material costMaterial,
        int costAmount,
        Material rewardMaterial,
        int rewardAmount,
        int maxPerDay
) {

    public static MarketTrade fromConfig(int slot, ConfigurationSection section) {
        ConfigurationSection display = section.getConfigurationSection("display");
        ConfigurationSection cost = section.getConfigurationSection("cost");
        ConfigurationSection reward = section.getConfigurationSection("reward");
        Material displayMat = parseMaterial(display != null ? display.getString("material") : null, Material.BARRIER);
        Material costMat = parseMaterial(cost != null ? cost.getString("material") : null, Material.BARRIER);
        Material rewardMat = parseMaterial(reward != null ? reward.getString("material") : null, Material.BARRIER);
        return new MarketTrade(
                slot,
                displayMat,
                display != null ? display.getString("name", "&fTrade") : "&fTrade",
                section.getStringList("lore"),
                costMat,
                cost != null ? cost.getInt("amount", 1) : 1,
                rewardMat,
                reward != null ? reward.getInt("amount", 1) : 1,
                Math.max(1, section.getInt("max-per-day", 1))
        );
    }

    private static Material parseMaterial(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name);
        return material != null ? material : fallback;
    }

    public String costLabel() {
        return formatStack(costMaterial, costAmount);
    }

    public String rewardLabel() {
        return formatStack(rewardMaterial, rewardAmount);
    }

    public static String formatStack(Material material, int amount) {
        String pretty = prettyMaterial(material);
        return amount + "x " + pretty;
    }

    public static String prettyMaterial(Material material) {
        if (material == null) {
            return "Unknown";
        }
        String raw = material.name().toLowerCase().replace('_', ' ');
        String[] parts = raw.split(" ");
        List<String> out = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            out.add(Character.toUpperCase(part.charAt(0)) + part.substring(1));
        }
        return String.join(" ", out);
    }
}
