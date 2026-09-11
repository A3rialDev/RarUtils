package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.security.SecurityUtil;
import org.bukkit.configuration.ConfigurationSection;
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
        if (!player.hasPermission("rarutils.devsettings")) {
            clearIfPresent(player);
            return plugin.getDevSettingsConfig().getBoolean("settings." + settingKey + ".default", false);
        }
        return isEnabled(player.getUniqueId(), settingKey);
    }

    public boolean isEnabled(UUID uuid, String settingKey) {
        String storagePath = path(uuid, settingKey);
        if (storage.contains(storagePath)) {
            return storage.getBoolean(storagePath);
        }
        return plugin.getDevSettingsConfig().getBoolean("settings." + settingKey + ".default", false);
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        setEnabled(player.getUniqueId(), settingKey, enabled);
    }

    public void setEnabled(UUID uuid, String settingKey, boolean enabled) {
        storage.set(path(uuid, settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("dev-settings", this::save);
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
        if (!player.hasPermission("rarutils.devsettings")) {
            clearIfPresent(player);
        }
    }

    private void clearIfPresent(Player player) {
        ConfigurationSection section = storage.getConfigurationSection("devs." + player.getUniqueId());
        if (section == null) {
            return;
        }
        boolean hadSecurityBypass = section.getBoolean(SecurityUtil.DEV_BYPASS_SETTING, false);
        storage.set("devs." + player.getUniqueId(), null);
        plugin.getAsyncExecutor().debouncedSave("dev-settings", this::save);
        if (hadSecurityBypass) {
            revokeSecurityBypassEffects(player);
        }
    }

    private void revokeSecurityBypassEffects(Player player) {
        if (!player.isOnline()) {
            return;
        }
        if (plugin.getObfuscationService() != null) {
            plugin.getObfuscationService().revealPlayer(player);
        }
        if (plugin.getAntiFreecamService() != null) {
            if (!plugin.getAntiFreecamService().strictChunkLoadingEnabled()) {
                plugin.getAntiFreecamService().resetPlayerSettings(player);
            } else {
                plugin.getAntiFreecamService().applyPlayerSettings(player);
            }
        }
    }

    private String path(UUID uuid, String settingKey) {
        return "devs." + uuid + "." + settingKey;
    }
}
