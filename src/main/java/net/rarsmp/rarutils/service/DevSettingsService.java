package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class DevSettingsService {

    private final RarUtils plugin;
    private FileConfiguration storage;

    public DevSettingsService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("dev-settings", "dev-settings.yml");
    }

    public void save() {
        plugin.getYamlBlobStore().saveYamlAsync("dev-settings", storage, "dev-settings");
    }

    public boolean isEnabled(Player player, String settingKey) {
        return storage.getBoolean(path(player.getUniqueId(), settingKey), false);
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
