package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.UUID;

public final class StaffSettingsService {

    private final RarUtils plugin;
    private FileConfiguration storage;

    public StaffSettingsService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("staff-settings", "staff-settings.yml");
    }

    public void save() {
        plugin.getYamlBlobStore().saveYamlAsync("staff-settings", storage, "staff-settings");
    }

    public boolean isEnabled(Player player, String settingKey) {
        return storage.getBoolean(path(player.getUniqueId(), settingKey), defaultFor(settingKey));
    }

    public boolean canSeeVanished(Player player) {
        return isEnabled(player, "vanish-see");
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        storage.set(path(player.getUniqueId(), settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("staff-settings", this::save);
    }

    public boolean toggle(Player player, String settingKey) {
        boolean next = !isEnabled(player, settingKey);
        setEnabled(player, settingKey, next);
        return next;
    }

    private boolean defaultFor(String settingKey) {
        return switch (settingKey) {
            case "vanish-see" -> true;
            default -> false;
        };
    }

    private String path(UUID uuid, String settingKey) {
        return "staff." + uuid + "." + settingKey;
    }
}
