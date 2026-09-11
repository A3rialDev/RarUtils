package net.rarsmp.rarutils.killeffects;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class KillEffectRegistry {

    private final Map<String, KillEffectDefinition> effects = new LinkedHashMap<>();

    public KillEffectRegistry(RarUtils plugin) {
        reload(plugin.getKillEffectsConfig());
    }

    public void reload(FileConfiguration config) {
        effects.clear();
        ConfigurationSection section = config.getConfigurationSection("effects");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry == null) {
                continue;
            }
            Material material = Material.matchMaterial(entry.getString("material", "BLAZE_POWDER"));
            if (material == null) {
                material = Material.BLAZE_POWDER;
            }
            String display = entry.getString("display", id);
            String description = entry.getString("description", "");
            String tier = entry.getString("tier", "Basic");
            String animation = entry.getString("animation", "spark").toLowerCase(Locale.ROOT);
            Color color = parseColor(entry.getString("color", "#FFFFFF"));
            String sound = entry.getString("sound", "");
            boolean defaultOwned = entry.getBoolean("default-owned", false);
            long price = entry.getLong("price", 0L);
            String key = id.toLowerCase(Locale.ROOT);
            effects.put(key, new KillEffectDefinition(
                    key, material, display, description, tier, animation, color, sound, defaultOwned, price));
        }
    }

    private static Color parseColor(String hex) {
        if (hex == null) {
            return Color.WHITE;
        }
        String value = hex.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        try {
            int rgb = Integer.parseInt(value, 16);
            return Color.fromRGB(rgb & 0xFFFFFF);
        } catch (NumberFormatException ex) {
            return Color.WHITE;
        }
    }

    public Optional<KillEffectDefinition> get(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(effects.get(id.toLowerCase(Locale.ROOT)));
    }

    public List<KillEffectDefinition> all() {
        return List.copyOf(effects.values());
    }

    public List<KillEffectDefinition> search(String query) {
        if (query == null || query.isBlank()) {
            return all();
        }
        String needle = query.toLowerCase(Locale.ROOT);
        List<KillEffectDefinition> out = new ArrayList<>();
        for (KillEffectDefinition effect : effects.values()) {
            if (effect.id().contains(needle)
                    || effect.display().toLowerCase(Locale.ROOT).contains(needle)
                    || effect.description().toLowerCase(Locale.ROOT).contains(needle)) {
                out.add(effect);
            }
        }
        return out;
    }

    public Map<String, KillEffectDefinition> map() {
        return Collections.unmodifiableMap(effects);
    }
}
