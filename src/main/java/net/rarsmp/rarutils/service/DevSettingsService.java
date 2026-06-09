package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;

public final class DevSettingsService {

    private final RarUtils plugin;
    private File storageFile;
    private FileConfiguration storage;

    public DevSettingsService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storageFile = new File(plugin.getDataFolder(), "dev-settings.yml");
        if (!storageFile.exists()) {
            storage = new YamlConfiguration();
            return;
        }
        storage = YamlConfiguration.loadConfiguration(storageFile);
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "dev-settings.yml");
        }
        try {
            storage.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save dev-settings.yml", exception);
        }
    }

    public boolean isEnabled(Player player, String settingKey) {
        return storage.getBoolean(path(player.getUniqueId(), settingKey), defaultFor(settingKey));
    }

    private boolean defaultFor(String settingKey) {
        var section = plugin.getDevSettingsConfig().getConfigurationSection("settings." + settingKey);
        return section != null && section.getBoolean("default", false);
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        storage.set(path(player.getUniqueId(), settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("dev-settings", this::save);
    }

    public boolean toggle(Player player, String settingKey) {
        boolean next = !isEnabled(player, settingKey);
        setEnabled(player, settingKey, next);
        return next;
    }

    private String path(UUID uuid, String settingKey) {
        return "devs." + uuid + "." + settingKey;
    }
}
