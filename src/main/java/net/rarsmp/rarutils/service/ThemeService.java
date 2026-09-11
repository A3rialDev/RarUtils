package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class ThemeService {

    private static final Pattern HASH_HEX = Pattern.compile("(?i)(?<![&#])#[0-9a-f]{6}\\b");

    /** Accent hex codes replaced with the orange primary (errors/close/yellow click hints stay). */
    private static final String[] ACCENT_HEX = {
            "55a3ff", "22ff5f", "2ba9fb", "55aaff", "3b9eff", "4dabf7",
            "339af0", "228be6", "51cf66", "40c057", "37b24d", "2f9e44",
            "15aabf", "12b886", "0ca678", "099268", "ffd43b", "fcc419",
            "fab005", "fd7e14", "ff922b", "ffb347", "efef22",
            "f629a1", "ff6b6b", "74c0fc", "63e6be", "ff8787", "69db7c",
            "4c6ef5", "364fc7", "1864ab", "1098ad", "087f5b"
    };

    /** Legacy accent codes mapped to gold/orange (&6). */
    private static final Pattern LEGACY_ACCENT = Pattern.compile("(?i)&([39ab])");

    private final RarUtils plugin;
    private FileConfiguration themeConfig;
    private Set<String> excluded = Set.of();
    private Set<String> purpleOnly = Set.of();
    private Set<String> prefixStripKeys = Set.of("prefix", "afk-prefix");
    private boolean enabled;
    private boolean prefixesEnabled;
    private String primary;
    private String light;
    private String highlight;

    public ThemeService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        themeConfig = ConfigLoader.loadUnthemed(plugin, "utils/theme.yml");
        enabled = themeConfig.getBoolean("enabled", false);
        prefixesEnabled = themeConfig.getBoolean("prefixes.enabled", false);
        primary = themeConfig.getString("orange.primary", "&#FF8C42");
        light = themeConfig.getString("orange.light", "&#FFB347");
        highlight = themeConfig.getString("orange.highlight", "&#FFD4A8");
        excluded = new HashSet<>();
        for (String path : themeConfig.getStringList("exclude")) {
            excluded.add(normalizePath(path));
        }
        purpleOnly = new HashSet<>();
        for (String path : themeConfig.getStringList("purple-only")) {
            purpleOnly.add(normalizePath(path));
        }
        prefixStripKeys = new HashSet<>();
        List<String> stripKeys = themeConfig.getStringList("prefixes.strip-keys");
        if (stripKeys == null || stripKeys.isEmpty()) {
            prefixStripKeys.add("prefix");
            prefixStripKeys.add("afk-prefix");
        } else {
            for (String key : stripKeys) {
                prefixStripKeys.add(key.toLowerCase(Locale.ROOT));
            }
        }
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean prefixesEnabled() {
        return prefixesEnabled;
    }

    public FileConfiguration getThemeConfig() {
        return themeConfig;
    }

    public FileConfiguration apply(String resourcePath, FileConfiguration source) {
        if (source == null) {
            return null;
        }
        String normalized = normalizePath(resourcePath);
        boolean applyOrange = enabled && !excluded.contains(normalized) && !purpleOnly.contains(normalized);
        boolean stripPrefixes = prefixesEnabled && !normalized.equals(normalizePath("utils/theme.yml"));
        if (!applyOrange && !stripPrefixes) {
            return source;
        }

        YamlConfiguration result = new YamlConfiguration();
        if (source.getDefaults() != null) {
            result.setDefaults(source.getDefaults());
        }
        if (applyOrange) {
            copyThemed(result, source);
        } else {
            copyPlain(result, source);
        }
        if (stripPrefixes) {
            stripPrefixKeys(result);
        }
        return result;
    }

    public String applyText(String input) {
        if (!enabled || input == null || input.isBlank()) {
            return input;
        }
        String result = input;
        for (String hex : ACCENT_HEX) {
            if (isProtectedHex(hex)) {
                continue;
            }
            result = replaceHex(result, hex, primaryHex());
        }
        result = HASH_HEX.matcher(result).replaceAll("#" + primaryHex());
        result = LEGACY_ACCENT.matcher(result).replaceAll("&6");
        result = result.replace("&#EFEF22", highlight).replace("&#efef22", highlight);
        return result;
    }

    public boolean disableWithPin(CommandSender sender, String pin) {
        if (!sender.hasPermission("rarutils.theme.manage")) {
            MessageUtil.sendFeature(sender, themeConfig, "no-permission");
            return false;
        }
        if (themeConfig.getBoolean("security.require-pin-to-disable", true)) {
            String expected = themeConfig.getString("security.revert-pin", "");
            if (expected == null || expected.isBlank() || !expected.equals(pin)) {
                MessageUtil.sendFeature(sender, themeConfig, "wrong-pin");
                return false;
            }
        }
        themeConfig.set("enabled", false);
        enabled = false;
        saveThemeConfig();
        MessageUtil.sendFeature(sender, themeConfig, "disabled");
        plugin.reloadPluginConfigs();
        return true;
    }

    public void enable(CommandSender sender) {
        if (!sender.hasPermission("rarutils.theme.manage")) {
            MessageUtil.sendFeature(sender, themeConfig, "no-permission");
            return;
        }
        themeConfig.set("enabled", true);
        enabled = true;
        saveThemeConfig();
        MessageUtil.sendFeature(sender, themeConfig, "enabled");
        plugin.reloadPluginConfigs();
    }

    public boolean disablePrefixesWithPin(CommandSender sender, String pin) {
        if (!sender.hasPermission("rarutils.theme.manage")) {
            MessageUtil.sendFeature(sender, themeConfig, "no-permission");
            return false;
        }
        if (themeConfig.getBoolean("prefixes.security.require-pin-to-disable", true)) {
            String expected = themeConfig.getString("prefixes.security.revert-pin", "");
            if (expected == null || expected.isBlank() || !expected.equals(pin)) {
                MessageUtil.sendFeature(sender, themeConfig, "prefixes-wrong-pin");
                return false;
            }
        }
        themeConfig.set("prefixes.enabled", false);
        prefixesEnabled = false;
        saveThemeConfig();
        MessageUtil.sendFeature(sender, themeConfig, "prefixes-disabled");
        plugin.reloadPluginConfigs();
        return true;
    }

    public void enablePrefixes(CommandSender sender) {
        if (!sender.hasPermission("rarutils.theme.manage")) {
            MessageUtil.sendFeature(sender, themeConfig, "no-permission");
            return;
        }
        themeConfig.set("prefixes.enabled", true);
        prefixesEnabled = true;
        saveThemeConfig();
        MessageUtil.sendFeature(sender, themeConfig, "prefixes-enabled");
        plugin.reloadPluginConfigs();
    }

    private void saveThemeConfig() {
        try {
            themeConfig.save(new java.io.File(plugin.getDataFolder(), "utils/theme.yml"));
        } catch (java.io.IOException ex) {
            plugin.getLogger().warning("Could not save theme.yml: " + ex.getMessage());
        }
    }

    private void stripPrefixKeys(ConfigurationSection section) {
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            if (value instanceof ConfigurationSection child) {
                stripPrefixKeys(child);
            } else if (prefixStripKeys.contains(key.toLowerCase(Locale.ROOT))) {
                section.set(key, "");
            }
        }
    }

    private void copyPlain(YamlConfiguration target, ConfigurationSection source) {
        for (String key : source.getKeys(false)) {
            Object value = source.get(key);
            if (value instanceof String str) {
                target.set(key, str);
            } else if (value instanceof ConfigurationSection section) {
                ConfigurationSection child = target.createSection(key);
                copyPlainSection(child, section);
            } else if (value instanceof List<?> list) {
                target.set(key, new ArrayList<>(list));
            } else {
                target.set(key, value);
            }
        }
    }

    private void copyPlainSection(ConfigurationSection target, ConfigurationSection source) {
        for (String key : source.getKeys(false)) {
            Object value = source.get(key);
            if (value instanceof String str) {
                target.set(key, str);
            } else if (value instanceof ConfigurationSection section) {
                ConfigurationSection child = target.createSection(key);
                copyPlainSection(child, section);
            } else if (value instanceof List<?> list) {
                target.set(key, new ArrayList<>(list));
            } else {
                target.set(key, value);
            }
        }
    }

    private void copyThemed(YamlConfiguration target, ConfigurationSection source) {
        for (String key : source.getKeys(false)) {
            Object value = source.get(key);
            if (value instanceof String str) {
                target.set(key, applyText(str));
            } else if (value instanceof ConfigurationSection section) {
                ConfigurationSection child = target.createSection(key);
                copyThemedSection(child, section);
            } else if (value instanceof List<?> list) {
                target.set(key, themeList(list));
            } else {
                target.set(key, value);
            }
        }
    }

    private void copyThemedSection(ConfigurationSection target, ConfigurationSection source) {
        for (String key : source.getKeys(false)) {
            Object value = source.get(key);
            if (value instanceof String str) {
                target.set(key, applyText(str));
            } else if (value instanceof ConfigurationSection section) {
                ConfigurationSection child = target.createSection(key);
                copyThemedSection(child, section);
            } else if (value instanceof List<?> list) {
                target.set(key, themeList(list));
            } else {
                target.set(key, value);
            }
        }
    }

    private List<?> themeList(List<?> list) {
        List<Object> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item instanceof String str) {
                out.add(applyText(str));
            } else {
                out.add(item);
            }
        }
        return out;
    }

    private static String normalizePath(String path) {
        return path.replace('\\', '/').toLowerCase(Locale.ROOT);
    }

    private String primaryHex() {
        return primary.replace("&#", "").replace("#", "");
    }

    private static String replaceHex(String input, String hexWithoutPrefix, String replacementHex) {
        String with = "&#" + hexWithoutPrefix;
        String result = input.replace(with, "&#" + replacementHex);
        return result.replace(with.toUpperCase(Locale.ROOT), "&#" + replacementHex);
    }

    private static boolean isProtectedHex(String hex) {
        String lower = hex.toLowerCase(Locale.ROOT);
        return lower.equals("ff5555") || lower.equals("ff0000") || lower.equals("e22f2f")
                || lower.equals("55ff55") || lower.equals("ffff00") || lower.equals("888888")
                || lower.equals("aaaaaa") || lower.equals("252525")
                || lower.equals("b347ff");
    }
}
