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
        return isEnabled(player.getUniqueId(), settingKey);
    }

    public boolean isEnabled(UUID uuid, String settingKey) {
        return storage.getBoolean(path(uuid, settingKey), defaultFor(settingKey));
    }

    /** Whether this staff member wants in-game alert messages for the given channel. */
    public boolean wantsAlert(Player player, String alertKey) {
        if (player == null || !plugin.getFeatureManager().isEnabled("staffsettings")) {
            return true;
        }
        return isEnabled(player, alertKey);
    }

    public boolean canSeeVanished(Player player) {
        return isEnabled(player, "vanish-see");
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        setEnabled(player.getUniqueId(), settingKey, enabled);
    }

    public void setEnabled(UUID uuid, String settingKey, boolean enabled) {
        storage.set(path(uuid, settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("staff-settings", this::save);
    }

    public boolean toggle(Player player, String settingKey) {
        return toggle(player.getUniqueId(), settingKey);
    }

    public boolean toggle(UUID uuid, String settingKey) {
        boolean next = !isEnabled(uuid, settingKey);
        setEnabled(uuid, settingKey, next);
        return next;
    }

    private boolean defaultFor(String settingKey) {
        return switch (settingKey) {
            case "vanish-see",
                 "punishment-alerts",
                 "client-join-alerts",
                 "cheat-client-alerts",
                 "sus-alerts",
                 "voice-mod-alerts",
                 "staff-join-alerts" -> true;
            default -> true;
        };
    }

    private String path(UUID uuid, String settingKey) {
        return "staff." + uuid + "." + settingKey;
    }
}
