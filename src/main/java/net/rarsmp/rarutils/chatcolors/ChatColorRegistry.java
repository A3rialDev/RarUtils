package net.rarsmp.rarutils.chatcolors;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ChatColorRegistry {

    private final Map<String, ChatColorDefinition> colors = new LinkedHashMap<>();
    private ChatColorDefinition featured;

    public ChatColorRegistry(RarUtils plugin) {
        reload(plugin);
    }

    public void reload(RarUtils plugin) {
        reload(plugin.getChatColorsConfig());
    }

    public void reload(FileConfiguration config) {
        colors.clear();
        featured = null;
        ConfigurationSection section = config.getConfigurationSection("colors");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ChatColorDefinition def = ChatColorDefinition.fromConfig(id, section.getConfigurationSection(id));
            if (def == null) {
                continue;
            }
            colors.put(def.id(), def);
            if (def.featured()) {
                featured = def;
            }
        }
    }

    public Optional<ChatColorDefinition> get(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(colors.get(id.toLowerCase(Locale.ROOT)));
    }

    public Optional<ChatColorDefinition> featured() {
        return Optional.ofNullable(featured);
    }

    public List<ChatColorDefinition> browseColors() {
        List<ChatColorDefinition> out = new ArrayList<>();
        for (ChatColorDefinition def : colors.values()) {
            if (!def.featured()) {
                out.add(def);
            }
        }
        return Collections.unmodifiableList(out);
    }

    public List<ChatColorDefinition> all() {
        return List.copyOf(colors.values());
    }

    public Map<String, ChatColorDefinition> map() {
        return Collections.unmodifiableMap(colors);
    }
}
