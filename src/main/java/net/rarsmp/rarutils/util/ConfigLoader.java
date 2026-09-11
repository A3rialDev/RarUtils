package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;

public final class ConfigLoader {

    private ConfigLoader() {
    }

    public static FileConfiguration load(RarUtils plugin, String resourcePath) {
        File file = new File(plugin.getDataFolder(), resourcePath);
        if (!file.exists()) {
            plugin.saveResource(resourcePath, false);
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        try (InputStream stream = plugin.getResource(resourcePath)) {
            if (stream != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(stream, StandardCharsets.UTF_8));
                config.setDefaults(defaults);
            }
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not load defaults for " + resourcePath, exception);
        }
        if (plugin.getThemeService() != null) {
            return plugin.getThemeService().apply(resourcePath, config);
        }
        return config;
    }

    /** Loads config without applying the orange theme (used for theme.yml itself). */
    public static FileConfiguration loadUnthemed(RarUtils plugin, String resourcePath) {
        File file = new File(plugin.getDataFolder(), resourcePath);
        if (!file.exists()) {
            plugin.saveResource(resourcePath, false);
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        try (InputStream stream = plugin.getResource(resourcePath)) {
            if (stream != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(stream, StandardCharsets.UTF_8));
                config.setDefaults(defaults);
            }
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not load defaults for " + resourcePath, exception);
        }
        return config;
    }
}
