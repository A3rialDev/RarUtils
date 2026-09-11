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
        if (!player.hasPermission("rarutils.admin.settings")) {
            clearIfPresent(player.getUniqueId());
            return defaultFor(settingKey);
        }
        return isEnabled(player.getUniqueId(), settingKey);
    }

    public boolean isEnabled(UUID uuid, String settingKey) {
        return storage.getBoolean(path(uuid, settingKey), defaultFor(settingKey));
    }

    public boolean bypassesChatFilter(Player player) {
        if (!player.hasPermission("rarutils.admin.settings")) {
            return false;
        }
        return isEnabled(player, "chat-filter-bypass");
    }

    public boolean bypassesVoiceFilter(Player player) {
        if (!player.hasPermission("rarutils.admin.settings")) {
            return false;
        }
        return isEnabled(player, "voice-filter-bypass");
    }

    public boolean bypassesAnticheat(Player player) {
        if (!player.hasPermission("rarutils.anticheat.bypass")) {
            return false;
        }
        return isEnabled(player, "anticheat-bypass");
    }

    public boolean bypassesGuard(Player player) {
        if (!player.hasPermission("rarutils.admin.settings")) {
            return false;
        }
        return isEnabled(player, "guard-bypass");
    }

    public boolean bypassesCombat(Player player) {
        if (!player.hasPermission("rarutils.admin.settings")) {
            return false;
        }
        return isEnabled(player, "combat-bypass");
    }

    public boolean bypassesTeleport(Player player) {
        if (!player.hasPermission("rarutils.admin.settings")) {
            return false;
        }
        return isEnabled(player, "teleport-bypass");
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        setEnabled(player.getUniqueId(), settingKey, enabled);
    }

    public void setEnabled(UUID uuid, String settingKey, boolean enabled) {
        storage.set(path(uuid, settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("admin-settings", this::save);
    }

    public boolean toggle(Player player, String settingKey) {
        return toggle(player.getUniqueId(), settingKey);
    }

    public boolean toggle(UUID uuid, String settingKey) {
        boolean next = !isEnabled(uuid, settingKey);
        setEnabled(uuid, settingKey, next);
        return next;
    }

    public void enforceAccess(Player player) {
        if (!player.hasPermission("rarutils.admin.settings")) {
            clearIfPresent(player.getUniqueId());
        }
    }

    private void clearIfPresent(UUID uuid) {
        if (storage.getConfigurationSection("admins." + uuid) == null) {
            return;
        }
        storage.set("admins." + uuid, null);
        plugin.getAsyncExecutor().debouncedSave("admin-settings", this::save);
    }

    private boolean defaultFor(String settingKey) {
        return "anticheat-bypass".equals(settingKey);
    }

    private String path(UUID uuid, String settingKey) {
        return "admins." + uuid + "." + settingKey;
    }
}
