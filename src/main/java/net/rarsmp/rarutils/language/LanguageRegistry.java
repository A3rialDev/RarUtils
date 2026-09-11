package net.rarsmp.rarutils.language;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LanguageRegistry {

    private final RarUtils plugin;
    private String defaultLanguage = "en";
    private List<LanguageDefinition> languages = List.of();
    private Map<String, FileConfiguration> bundles = Map.of();

    public LanguageRegistry(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        FileConfiguration config = plugin.getLanguageConfig();
        defaultLanguage = normalize(config.getString("default-language", "en"));
        Map<String, LanguageDefinition> loaded = new LinkedHashMap<>();
        ConfigurationSection section = config.getConfigurationSection("languages");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(key);
                if (entry == null) {
                    continue;
                }
                String id = normalize(key);
                String name = entry.getString("name", id);
                Material icon = Material.matchMaterial(entry.getString("icon", "PAPER"));
                if (icon == null) {
                    icon = Material.PAPER;
                }
                int order = entry.getInt("order", loaded.size());
                String texture = entry.getString("texture", "");
                loaded.put(id, new LanguageDefinition(id, name, icon, texture, order));
            }
        }
        languages = loaded.values().stream()
                .sorted(java.util.Comparator.comparingInt(LanguageDefinition::slotOrder))
                .toList();
        loadBundles();
    }

    private void loadBundles() {
        Map<String, FileConfiguration> loaded = new LinkedHashMap<>();
        File folder = new File(plugin.getDataFolder(), "utils/i18n");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        for (LanguageDefinition language : languages) {
            File file = new File(folder, language.id() + ".yml");
            if (!file.exists()) {
                String resourcePath = "utils/i18n/" + language.id() + ".yml";
                if (plugin.getResource(resourcePath) != null) {
                    plugin.saveResource(resourcePath, false);
                }
            }
            if (file.exists()) {
                loaded.put(language.id(), YamlConfiguration.loadConfiguration(file));
            }
        }
        File english = new File(folder, "en.yml");
        if (!english.exists() && plugin.getResource("utils/i18n/en.yml") != null) {
            plugin.saveResource("utils/i18n/en.yml", false);
        }
        if (english.exists()) {
            loaded.putIfAbsent("en", YamlConfiguration.loadConfiguration(english));
        }
        bundles = Collections.unmodifiableMap(loaded);
    }

    public String defaultLanguage() {
        return defaultLanguage;
    }

    public List<LanguageDefinition> languages() {
        return languages;
    }

    public LanguageDefinition get(String id) {
        if (id == null) {
            return null;
        }
        String normalized = normalize(id);
        for (LanguageDefinition language : languages) {
            if (language.id().equals(normalized)) {
                return language;
            }
        }
        return null;
    }

    public boolean isSupported(String id) {
        return get(id) != null;
    }

    public String normalize(String id) {
        if (id == null || id.isBlank()) {
            return defaultLanguage;
        }
        return id.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    }

    public String mapClientLocale(String clientLocale) {
        if (clientLocale == null || clientLocale.isBlank()) {
            return defaultLanguage;
        }
        String normalized = normalize(clientLocale);
        if (isSupported(normalized)) {
            return normalized;
        }
        int underscore = normalized.indexOf('_');
        if (underscore > 0) {
            String base = normalized.substring(0, underscore);
            if (isSupported(base)) {
                return base;
            }
        }
        for (LanguageDefinition language : languages) {
            if (language.id().startsWith(normalized) || normalized.startsWith(language.id())) {
                return language.id();
            }
        }
        return defaultLanguage;
    }

    public FileConfiguration bundle(String languageId) {
        return bundles.get(normalize(languageId));
    }

    public String bundleText(String languageId, String key, String fallback) {
        FileConfiguration bundle = bundles.get(normalize(languageId));
        if (bundle == null) {
            bundle = bundles.get(defaultLanguage);
        }
        if (bundle != null && bundle.contains(key)) {
            return bundle.getString(key, fallback);
        }
        FileConfiguration english = bundles.get(defaultLanguage);
        if (english != null && english.contains(key)) {
            return english.getString(key, fallback);
        }
        return fallback;
    }

    public List<String> bundleList(String languageId, String key, List<String> fallback) {
        FileConfiguration bundle = bundles.get(normalize(languageId));
        if (bundle != null && bundle.contains(key)) {
            return bundle.getStringList(key);
        }
        FileConfiguration english = bundles.get(defaultLanguage);
        if (english != null && english.contains(key)) {
            return english.getStringList(key);
        }
        return fallback;
    }
}
