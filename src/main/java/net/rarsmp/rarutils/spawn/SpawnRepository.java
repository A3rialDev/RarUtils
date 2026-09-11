package net.rarsmp.rarutils.spawn;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

public final class SpawnRepository {

    private final RarUtils plugin;
    private File configFile;

    public SpawnRepository(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void bind(FileConfiguration config) {
        configFile = new File(plugin.getDataFolder(), "utils/gameplay/spawn.yml");
    }

    public String nextPointId() {
        FileConfiguration config = plugin.getSpawnConfig();
        ConfigurationSection points = config.getConfigurationSection("points");
        int max = 0;
        if (points != null) {
            for (String key : points.getKeys(false)) {
                try {
                    max = Math.max(max, Integer.parseInt(key));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return String.valueOf(max + 1);
    }

    public boolean setSpawnPoint(Player player, String name) {
        FileConfiguration config = plugin.getSpawnConfig();
        String id = name.toLowerCase(Locale.ROOT);
        Location location = player.getLocation();
        String base = "points." + id + ".";

        config.set(base + "enabled", true);
        config.set(base + "max-players", config.getInt(base + "max-players", 100));
        config.set(base + "location.world", location.getWorld().getName());
        config.set(base + "location.x", location.getX());
        config.set(base + "location.y", location.getY());
        config.set(base + "location.z", location.getZ());
        config.set(base + "location.yaw", location.getYaw());
        config.set(base + "location.pitch", location.getPitch());

        if (!config.contains(base + "enabled-item.material")) {
            config.set(base + "enabled-item.material", "BEACON");
            config.set(base + "enabled-item.name", "&#20e3b2&lSpawn " + id);
            config.set(base + "enabled-item.lore", defaultPointLore(id));
            config.set(base + "full-item.material", "REDSTONE_BLOCK");
            config.set(base + "full-item.name", "&#FF5555&lSpawn " + id);
            config.set(base + "full-item.lore", defaultFullLore());
        }

        addToGuiPages(config, id);
        if (!config.contains("default-spawn") || "1".equals(id)) {
            config.set("default-spawn", id);
        }
        saveNow(config);
        invalidateCaches();
        return true;
    }

    private void invalidateCaches() {
        if (plugin.getSpawnTeleportService() != null) {
            plugin.getSpawnTeleportService().rebuildCache();
        }
    }

    private List<String> defaultPointLore(String id) {
        return List.of(
                "&8Spawn Selector",
                "&7",
                "&#20e3b2Information:",
                "&#EFEF22&#FFFFFFTeleport to spawn area " + id + ".",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to teleport"
        );
    }

    private List<String> defaultFullLore() {
        return List.of(
                "&8Spawn Selector",
                "&7",
                "&#FF5555Information:",
                "&#EFEF22&#FFFFFFThis spawn area is full."
        );
    }

    private void addToGuiPages(FileConfiguration config, String id) {
        List<String> pages = new ArrayList<>(config.getStringList("gui.pages"));
        if (!pages.contains(id)) {
            pages.add(id);
            config.set("gui.pages", pages);
        }
    }

    private void scheduleSave() {
        plugin.getAsyncExecutor().debouncedSave("spawn-config", () -> saveNow(plugin.getSpawnConfig()));
    }

    public boolean removeSpawnPoint(String name) {
        FileConfiguration config = plugin.getSpawnConfig();
        String id = name.toLowerCase(Locale.ROOT);
        if (config.getConfigurationSection("points." + id) == null) {
            return false;
        }
        config.set("points." + id, null);
        List<String> pages = new ArrayList<>(config.getStringList("gui.pages"));
        pages.remove(id);
        config.set("gui.pages", pages);
        String defaultSpawn = config.getString("default-spawn", "");
        if (id.equalsIgnoreCase(defaultSpawn)) {
            if (pages.isEmpty()) {
                config.set("default-spawn", null);
            } else {
                config.set("default-spawn", pages.getFirst());
            }
        }
        scheduleSave();
        invalidateCaches();
        return true;
    }

    private boolean saveNow(FileConfiguration config) {
        if (configFile == null) {
            configFile = new File(plugin.getDataFolder(), "utils/gameplay/spawn.yml");
        }
        if (!(config instanceof YamlConfiguration yaml)) {
            return false;
        }
        try {
            yaml.save(configFile);
            return true;
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save spawn config", exception);
            return false;
        }
    }
}
