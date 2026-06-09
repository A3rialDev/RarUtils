package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class PlayerSettingsService {

    private final RarUtils plugin;
    private FileConfiguration storage;

    public PlayerSettingsService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("player-settings", "player-settings.yml");
    }

    public void save() {
        plugin.getYamlBlobStore().saveYamlAsync("player-settings", storage, "player-settings");
    }

    public boolean isEnabled(Player player, String settingKey) {
        return storage.getBoolean(path(player.getUniqueId(), settingKey), false);
    }

    public boolean getBooleanOrDefault(Player player, String settingKey, boolean defaultValue) {
        String key = path(player.getUniqueId(), settingKey);
        if (!storage.contains(key)) {
            return defaultValue;
        }
        return storage.getBoolean(key, defaultValue);
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        storage.set(path(player.getUniqueId(), settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("player-settings", this::save);
    }

    public boolean toggle(Player player, String settingKey) {
        boolean next = !isEnabled(player, settingKey);
        setEnabled(player, settingKey, next);
        return next;
    }

    private String path(UUID uuid, String settingKey) {
        return "players." + uuid + "." + settingKey;
    }
}
