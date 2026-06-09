package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;

public class PunishPresetManager {

    private final RarUtils plugin;

    private final LinkedHashMap<String, PunishPreset> presets = new LinkedHashMap<>();

    public PunishPresetManager(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        presets.clear();
        File file = new File(plugin.getDataFolder(), "utils/gameplay/punish.yml");
        if (!file.exists()) {
            plugin.saveResource("utils/gameplay/punish.yml", false);
        }
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("presets");
        if (section == null) return;

        for (String key : section.getKeys(false)) {
            String typeName = section.getString(key + ".type", "WARN").toUpperCase();
            PunishType type = PunishType.fromString(typeName);
            if (type == null) {
                plugin.getLogger().warning("[PunishPresets] Unknown type '" + typeName + "' for preset '" + key + "', skipping.");
                continue;
            }
            String duration = section.getString(key + ".duration", "perm");
            presets.put(key.toLowerCase(), new PunishPreset(key, type, duration));
        }
        plugin.getLogger().info("[PunishPresets] Loaded " + presets.size() + " preset(s).");
    }

    public PunishPreset get(String name) {
        return presets.get(name.toLowerCase());
    }

    public List<String> getNames() {
        List<String> names = new ArrayList<>();
        for (PunishPreset p : presets.values()) names.add(p.getName());
        return names;
    }
}
