package net.rarsmp.rarutils.killeffects;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerKillEffectService {

    private final RarUtils plugin;
    private final KillEffectRegistry registry;
    private final Map<UUID, PlayerKillEffectProfile> profiles = new ConcurrentHashMap<>();

    public PlayerKillEffectService(RarUtils plugin, KillEffectRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
        load();
    }

    public KillEffectRegistry registry() {
        return registry;
    }

    public void reload() {
        registry.reload(plugin.getKillEffectsConfig());
        load();
    }

    public void load() {
        profiles.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("player-killeffects", "data/player-killeffects.yml");
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                profiles.put(uuid, readProfile(uuid, config.getConfigurationSection(key)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private PlayerKillEffectProfile readProfile(UUID uuid, ConfigurationSection section) {
        if (section == null) {
            return defaultProfile(uuid);
        }
        Set<String> owned = new HashSet<>(section.getStringList("owned"));
        String selected = section.getString("selected", "");
        for (KillEffectDefinition effect : registry.all()) {
            if (effect.defaultOwned()) {
                owned.add(effect.id());
            }
        }
        if (selected != null && selected.equalsIgnoreCase("default")) {
            selected = "";
        }
        return new PlayerKillEffectProfile(uuid, owned, selected == null ? "" : selected.toLowerCase(Locale.ROOT));
    }

    private PlayerKillEffectProfile defaultProfile(UUID uuid) {
        Set<String> owned = new HashSet<>();
        for (KillEffectDefinition effect : registry.all()) {
            if (effect.defaultOwned()) {
                owned.add(effect.id());
            }
        }
        return new PlayerKillEffectProfile(uuid, owned, "");
    }

    public PlayerKillEffectProfile getProfile(UUID uuid) {
        return profiles.computeIfAbsent(uuid, this::defaultProfile);
    }

    public boolean owns(UUID uuid, String effectId) {
        if (effectId == null || effectId.isBlank() || effectId.equalsIgnoreCase("default")) {
            return false;
        }
        return getProfile(uuid).owned().contains(effectId.toLowerCase(Locale.ROOT));
    }

    public void grantEffect(UUID uuid, String effectId) {
        if (effectId == null || effectId.isBlank()) {
            return;
        }
        PlayerKillEffectProfile profile = getProfile(uuid);
        profile.owned().add(effectId.toLowerCase(Locale.ROOT));
        saveAsync();
    }

    public void setSelected(UUID uuid, String effectId) {
        PlayerKillEffectProfile profile = getProfile(uuid);
        if (effectId == null || effectId.isBlank() || effectId.equalsIgnoreCase("default")) {
            profile.selected("");
        } else {
            profile.selected(effectId.toLowerCase(Locale.ROOT));
        }
        saveAsync();
    }

    public void clearSelected(UUID uuid) {
        setSelected(uuid, "");
    }

    public String getSelectedId(UUID uuid) {
        return getProfile(uuid).selected();
    }

    private void saveAsync() {
        plugin.getAsyncExecutor().debouncedSave("player-killeffects", this::saveAll);
    }

    private void saveAll() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerKillEffectProfile> entry : profiles.entrySet()) {
            PlayerKillEffectProfile profile = entry.getValue();
            String path = entry.getKey().toString();
            yaml.set(path + ".owned", new ArrayList<>(profile.owned()));
            yaml.set(path + ".selected", profile.selected());
        }
        plugin.getYamlBlobStore().saveYamlSync("player-killeffects", yaml);
    }
}
