package net.rarsmp.rarutils.chatcolors;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerChatColorService {

    private final RarUtils plugin;
    private final ChatColorRegistry registry;
    private final Map<UUID, PlayerChatColorProfile> profiles = new ConcurrentHashMap<>();

    public PlayerChatColorService(RarUtils plugin, ChatColorRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
        load();
    }

    public ChatColorRegistry registry() {
        return registry;
    }

    public void reload() {
        registry.reload(plugin);
        load();
    }

    public void load() {
        profiles.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("player-chatcolors", "data/player-chatcolors.yml");
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                profiles.put(uuid, readProfile(uuid, config.getConfigurationSection(key)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private PlayerChatColorProfile readProfile(UUID uuid, org.bukkit.configuration.ConfigurationSection section) {
        Set<String> owned = new HashSet<>();
        if (section != null) {
            owned.addAll(section.getStringList("owned"));
            for (ChatColorDefinition def : registry.all()) {
                if (def.defaultOwned()) {
                    owned.add(def.id());
                }
            }
            String selected = section.getString("selected", "");
            return new PlayerChatColorProfile(uuid, owned, selected);
        }
        return defaultProfile(uuid);
    }

    private PlayerChatColorProfile defaultProfile(UUID uuid) {
        Set<String> owned = new HashSet<>();
        for (ChatColorDefinition def : registry.all()) {
            if (def.defaultOwned()) {
                owned.add(def.id());
            }
        }
        return new PlayerChatColorProfile(uuid, owned, "");
    }

    public PlayerChatColorProfile getProfile(UUID uuid) {
        return profiles.computeIfAbsent(uuid, this::defaultProfile);
    }

    public boolean owns(UUID uuid, String colorId) {
        if (colorId == null || colorId.isBlank()) {
            return false;
        }
        return getProfile(uuid).owned().contains(colorId.toLowerCase(Locale.ROOT));
    }

    public void grant(UUID uuid, String colorId) {
        if (colorId == null || colorId.isBlank()) {
            return;
        }
        getProfile(uuid).owned().add(colorId.toLowerCase(Locale.ROOT));
        saveAsync(uuid);
    }

    public void setSelected(UUID uuid, String colorId) {
        PlayerChatColorProfile profile = getProfile(uuid);
        if (colorId == null || colorId.isBlank()) {
            profile.selected("");
        } else {
            profile.selected(colorId.toLowerCase(Locale.ROOT));
        }
        saveAsync(uuid);
    }

    public void clearSelected(UUID uuid) {
        setSelected(uuid, "");
    }

    public String getSelectedId(UUID uuid) {
        return getProfile(uuid).selected();
    }

    public Optional<ChatColorDefinition> getSelected(UUID uuid) {
        String id = getSelectedId(uuid);
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return registry.get(id);
    }

    private void saveAsync(UUID uuid) {
        plugin.getAsyncExecutor().debouncedSave("player-chatcolors", this::saveAll);
    }

    private void saveAll() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerChatColorProfile> entry : profiles.entrySet()) {
            PlayerChatColorProfile profile = entry.getValue();
            String path = entry.getKey().toString();
            yaml.set(path + ".owned", new java.util.ArrayList<>(profile.owned()));
            yaml.set(path + ".selected", profile.selected());
        }
        plugin.getYamlBlobStore().saveYamlSync("player-chatcolors", yaml);
    }
}
