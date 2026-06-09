package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class AdminSettingsService {

    private final RarUtils plugin;
    private FileConfiguration storage;

    public AdminSettingsService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("admin-settings", "admin-settings.yml");
    }

    public void save() {
        plugin.getYamlBlobStore().saveYamlAsync("admin-settings", storage, "admin-settings");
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
