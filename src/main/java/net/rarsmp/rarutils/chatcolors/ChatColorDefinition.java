package net.rarsmp.rarutils.chatcolors;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public record ChatColorDefinition(
        String id,
        ChatColorType type,
        Material material,
        String displayName,
        String description,
        long price,
        String color,
        List<String> gradient,
        boolean defaultOwned,
        boolean featured
) {

    public static ChatColorDefinition fromConfig(String id, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        List<String> gradient = section.getStringList("gradient");
        if (gradient.isEmpty()) {
            gradient = section.getStringList("colors");
        }
        return new ChatColorDefinition(
                id.toLowerCase(Locale.ROOT),
                ChatColorType.fromConfig(section.getString("type", "solid")),
                material,
                section.getString("display", section.getString("name", id)),
                section.getString("description", ""),
                Math.max(0L, section.getLong("price", section.getInt("price-shards", 0))),
                section.getString("color", "&#FFFFFF"),
                List.copyOf(gradient),
                section.getBoolean("default-owned", false),
                section.getBoolean("featured", false)
        );
    }

    public String previewSample() {
        return switch (type) {
            case SOLID, BOLD -> color + "Sample";
            case GRADIENT -> buildGradientPreview();
            case RAINBOW -> "&#FF5555R&#FFAA00a&#FFFF00i&#55FF55n&#55AAFFb&#AA55FFo&#FF55FFw";
        };
    }

    private String buildGradientPreview() {
        if (gradient.isEmpty()) {
            return color + "Sample";
        }
        String text = "Sample";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            String hex = gradient.get(i % gradient.size());
            out.append(hex).append(text.charAt(i));
        }
        return out.toString();
    }
}
