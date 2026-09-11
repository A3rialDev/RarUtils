package net.rarsmp.rarutils.tags;

import net.rarsmp.rarutils.RarUtils;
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

public final class TagRegistry {

    private final Map<String, TagDefinition> tags = new LinkedHashMap<>();

    public TagRegistry(RarUtils plugin) {
        reload(plugin.getTagsConfig());
    }

    public void reload(FileConfiguration config) {
        tags.clear();
        ConfigurationSection section = config.getConfigurationSection("tags");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry == null) {
                continue;
            }
            Material material = Material.matchMaterial(entry.getString("material", "NAME_TAG"));
            if (material == null) {
                material = Material.NAME_TAG;
            }
            String display = TagFormatting.buildDisplay(entry, id);
            String description = entry.getString("description", "");
            boolean defaultOwned = entry.getBoolean("default-owned", false);
            List<String> gradient = entry.getStringList("gradient");
            if (gradient.isEmpty()) {
                gradient = entry.getStringList("colors");
            }
            tags.put(id.toLowerCase(Locale.ROOT), new TagDefinition(
                    id.toLowerCase(Locale.ROOT), material, display, description, defaultOwned, List.copyOf(gradient)));
        }
    }

    public Optional<TagDefinition> get(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(tags.get(id.toLowerCase(Locale.ROOT)));
    }

    public List<TagDefinition> all() {
        return List.copyOf(tags.values());
    }

    public List<TagDefinition> search(String query) {
        if (query == null || query.isBlank()) {
            return all();
        }
        String needle = query.toLowerCase(Locale.ROOT);
        List<TagDefinition> out = new ArrayList<>();
        for (TagDefinition tag : tags.values()) {
            if (tag.id().contains(needle)
                    || tag.display().toLowerCase(Locale.ROOT).contains(needle)
                    || tag.description().toLowerCase(Locale.ROOT).contains(needle)) {
                out.add(tag);
            }
        }
        return out;
    }

    public Map<String, TagDefinition> map() {
        return Collections.unmodifiableMap(tags);
    }
}
