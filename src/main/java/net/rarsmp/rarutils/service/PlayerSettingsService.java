package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import org.bukkit.configuration.file.FileConfiguration;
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
        return getBooleanOrDefault(player.getUniqueId(), settingKey, defaultValue);
    }

    public boolean getBooleanOrDefault(UUID uuid, String settingKey, boolean defaultValue) {
        String key = path(uuid, settingKey);
        if (!storage.contains(key)) {
            return defaultValue;
        }
        return storage.getBoolean(key, defaultValue);
    }

    public void setEnabled(Player player, String settingKey, boolean enabled) {
        setEnabled(player.getUniqueId(), settingKey, enabled);
    }

    public void setEnabled(UUID uuid, String settingKey, boolean enabled) {
        storage.set(path(uuid, settingKey), enabled);
        plugin.getAsyncExecutor().debouncedSave("player-settings", this::save);
    }

    public boolean resolveEnabled(Player player, String settingKey, boolean defaultValue) {
        return getBooleanOrDefault(player, settingKey, defaultValue);
    }

    public boolean resolveEnabled(Player player, FileConfiguration settingsConfig, String settingKey) {
        return resolveEnabled(player.getUniqueId(), settingsConfig, settingKey);
    }

    public boolean resolveEnabled(UUID uuid, FileConfiguration settingsConfig, String settingKey) {
        org.bukkit.configuration.ConfigurationSection section = settingsConfig.getConfigurationSection("settings." + settingKey);
        boolean defaultValue = section != null && section.getBoolean("default", false);
        return getBooleanOrDefault(uuid, settingKey, defaultValue);
    }

    public MessageDelivery filterDelivery(Player player, MessageDelivery delivery) {
        if (delivery == null) {
            return null;
        }
        boolean actionbar = getBooleanOrDefault(player, "actionbar-messages", true);
        boolean chat = getBooleanOrDefault(player, "chat-messages", true);
        return switch (delivery) {
            case BOTH -> {
                if (actionbar && chat) {
                    yield MessageDelivery.BOTH;
                }
                if (chat) {
                    yield MessageDelivery.CHAT;
                }
                if (actionbar) {
                    yield MessageDelivery.ACTIONBAR;
                }
                yield null;
            }
            case ACTIONBAR -> actionbar ? MessageDelivery.ACTIONBAR : null;
            case CHAT -> chat ? MessageDelivery.CHAT : null;
        };
    }

    public boolean toggle(Player player, String settingKey) {
        return toggle(player.getUniqueId(), settingKey);
    }

    public boolean toggle(UUID uuid, String settingKey) {
        boolean current = resolveEnabled(uuid, plugin.getSettingsConfig(), settingKey);
        boolean next = !current;
        setEnabled(uuid, settingKey, next);
        return next;
    }

    public boolean isNametagVisibilityEnabled(Player player) {
        return getBooleanOrDefault(player, "nametag-visibility", false);
    }

    public boolean isNameScramblingEnabled(Player player) {
        return getBooleanOrDefault(player, "name-scrambling", false);
    }

    private String path(UUID uuid, String settingKey) {
        return "players." + uuid + "." + settingKey;
    }
}
