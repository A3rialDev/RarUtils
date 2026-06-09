package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;

public final class AdminSettingsService {

    private final RarUtils plugin;
    private File storageFile;
    private FileConfiguration storage;

    public AdminSettingsService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storageFile = new File(plugin.getDataFolder(), "admin-settings.yml");
        if (!storageFile.exists()) {
            storage = new YamlConfiguration();
            return;
        }
        storage = YamlConfiguration.loadConfiguration(storageFile);
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "admin-settings.yml");
        }
        try {
            storage.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save admin-settings.yml", exception);
        }
    }

    public boolean isEnabled(Player player, String settingKey) {
        return storage.getBoolean(path(player.getUniqueId(), settingKey), defaultFor(settingKey));
    }

    public boolean bypassesPunishments(Player player) {
        return isEnabled(player, "punishment-bypass");
    }

    public boolean bypassesMutes(Player player) {
        if (bypassesPunishments(player)) {
            return true;
        }
        return isEnabled(player, "mute-bypass");
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        storage.set(path(player.getUniqueId(), settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("admin-settings", this::save);
    }

    public boolean toggle(Player player, String settingKey) {
        boolean next = !isEnabled(player, settingKey);
        setEnabled(player, settingKey, next);
        return next;
    }

    private boolean defaultFor(String settingKey) {
        return "punishment-bypass".equals(settingKey);
    }

    private String path(UUID uuid, String settingKey) {
        return "admins." + uuid + "." + settingKey;
    }
}
