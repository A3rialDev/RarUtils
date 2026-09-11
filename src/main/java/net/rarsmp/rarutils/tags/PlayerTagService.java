package net.rarsmp.rarutils.tags;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerTagService {

    private final RarUtils plugin;
    private final TagRegistry registry;
    private final Map<UUID, PlayerTagProfile> profiles = new ConcurrentHashMap<>();

    public PlayerTagService(RarUtils plugin, TagRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
        load();
    }

    public TagRegistry registry() {
        return registry;
    }

    public void reload() {
        registry.reload(plugin.getTagsConfig());
        load();
    }

    public void load() {
        profiles.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("player-tags", "data/player-tags.yml");
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                profiles.put(uuid, readProfile(uuid, config.getConfigurationSection(key)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private PlayerTagProfile readProfile(UUID uuid, org.bukkit.configuration.ConfigurationSection section) {
        if (section == null) {
            return defaultProfile(uuid);
        }
        Set<String> owned = new HashSet<>(section.getStringList("owned"));
        Set<String> favorites = new HashSet<>(section.getStringList("favorites"));
        String selected = section.getString("selected", "");
        for (TagDefinition tag : registry.all()) {
            if (tag.defaultOwned()) {
                owned.add(tag.id());
            }
        }
        if (selected != null && selected.equalsIgnoreCase("default")) {
            selected = "";
        }
        return new PlayerTagProfile(uuid, owned, favorites, selected == null ? "" : selected.toLowerCase(Locale.ROOT));
    }

    private PlayerTagProfile defaultProfile(UUID uuid) {
        Set<String> owned = new HashSet<>();
        for (TagDefinition tag : registry.all()) {
            if (tag.defaultOwned()) {
                owned.add(tag.id());
            }
        }
        return new PlayerTagProfile(uuid, owned, new HashSet<>(), "");
    }

    public PlayerTagProfile getProfile(UUID uuid) {
        return profiles.computeIfAbsent(uuid, this::defaultProfile);
    }

    public boolean owns(UUID uuid, String tagId) {
        if (tagId == null || tagId.isBlank() || tagId.equalsIgnoreCase("default")) {
            return false;
        }
        return getProfile(uuid).owned().contains(tagId.toLowerCase(Locale.ROOT));
    }

    public void grantTag(UUID uuid, String tagId) {
        if (tagId == null || tagId.isBlank()) {
            return;
        }
        PlayerTagProfile profile = getProfile(uuid);
        profile.owned().add(tagId.toLowerCase(Locale.ROOT));
        saveAsync(uuid);
    }

    public void setSelected(UUID uuid, String tagId) {
        PlayerTagProfile profile = getProfile(uuid);
        if (tagId == null || tagId.isBlank() || tagId.equalsIgnoreCase("default")) {
            profile.selected("");
        } else {
            profile.selected(tagId.toLowerCase(Locale.ROOT));
        }
        saveAsync(uuid);
    }

    public void clearSelected(UUID uuid) {
        setSelected(uuid, "");
    }

    public String getSelectedId(UUID uuid) {
        return getProfile(uuid).selected();
    }

    public String getSelectedDisplay(UUID uuid) {
        String selected = getSelectedId(uuid);
        if (selected == null || selected.isBlank()) {
            return "";
        }
        return registry.get(selected).map(TagDefinition::formattedDisplay).orElse("");
    }

    /** Chat fragment shown after the player name: {@code  &8[tag]&8}. Empty when none equipped. */
    public String getSelectedChatFragment(UUID uuid) {
        String display = getSelectedDisplay(uuid);
        if (display == null || display.isBlank()) {
            return "";
        }
        return " &8[" + display + "&8]";
    }

    public boolean toggleFavorite(UUID uuid, String tagId) {
        if (tagId == null || tagId.isBlank()) {
            return false;
        }
        String normalized = tagId.toLowerCase(Locale.ROOT);
        PlayerTagProfile profile = getProfile(uuid);
        if (profile.favorites().contains(normalized)) {
            profile.favorites().remove(normalized);
            saveAsync(uuid);
            return false;
        }
        profile.favorites().add(normalized);
        saveAsync(uuid);
        return true;
    }

    public boolean isFavorite(UUID uuid, String tagId) {
        return getProfile(uuid).favorites().contains(tagId.toLowerCase(Locale.ROOT));
    }

    private void saveAsync(UUID uuid) {
        plugin.getAsyncExecutor().debouncedSave("player-tags", this::saveAll);
    }

    private void saveAll() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerTagProfile> entry : profiles.entrySet()) {
            PlayerTagProfile profile = entry.getValue();
            String path = entry.getKey().toString();
            yaml.set(path + ".owned", new java.util.ArrayList<>(profile.owned()));
            yaml.set(path + ".favorites", new java.util.ArrayList<>(profile.favorites()));
            yaml.set(path + ".selected", profile.selected());
        }
        plugin.getYamlBlobStore().saveYamlSync("player-tags", yaml);
    }
}
