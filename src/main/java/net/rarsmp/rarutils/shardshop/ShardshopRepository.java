package net.rarsmp.rarutils.shardshop;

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

public final class ShardshopRepository {

    private final RarUtils plugin;
    private File configFile;

    public ShardshopRepository(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void bind(FileConfiguration config) {
        configFile = new File(plugin.getDataFolder(), "utils/gameplay/shardshop.yml");
    }

    public boolean setAfkWorld(Player player) {
        FileConfiguration config = plugin.getShardshopConfig();
        String worldName = player.getWorld().getName();
        config.set("afk-world", worldName);
        config.set("afk-zone.mode", "world");
        writeWorldTeleportPoint(player);
        scheduleSave();
        invalidateCaches();
        return true;
    }

    public String nextAfkPointId() {
        FileConfiguration config = plugin.getShardshopConfig();
        ConfigurationSection points = config.getConfigurationSection("points");
        int max = 0;
        if (points != null) {
            for (String key : points.getKeys(false)) {
                if ("world".equalsIgnoreCase(key)) {
                    continue;
                }
                try {
                    max = Math.max(max, Integer.parseInt(key));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return String.valueOf(max + 1);
    }

    public boolean setAfkPoint(Player player, String name) {
        FileConfiguration config = plugin.getShardshopConfig();
        String id = name.toLowerCase(Locale.ROOT);
        Location location = player.getLocation();
        String base = "points." + id + ".";

        config.set(base + "enabled", true);
        config.set(base + "world-arena", false);
        config.set(base + "max-players", config.getInt(base + "max-players", 100));
        config.set(base + "location.world", location.getWorld().getName());
        config.set(base + "location.x", location.getX());
        config.set(base + "location.y", location.getY());
        config.set(base + "location.z", location.getZ());
        config.set(base + "location.yaw", location.getYaw());
        config.set(base + "location.pitch", location.getPitch());

        List<String> regions = plugin.getWorldGuardAfkHook().getRegionIdsAt(location);
        if (!regions.isEmpty()) {
            String region = regions.getFirst();
            config.set(base + "worldguard-region", region);
            List<String> regionNames = new ArrayList<>(config.getStringList("worldguard.region-names"));
            String lower = region.toLowerCase(Locale.ROOT);
            if (!regionNames.stream().map(entry -> entry.toLowerCase(Locale.ROOT)).toList().contains(lower)) {
                regionNames.add(region);
                config.set("worldguard.region-names", regionNames);
            }
        }

        if (!config.contains(base + "enabled-item.material")) {
            config.set(base + "enabled-item.material", "AMETHYST_BLOCK");
            config.set(base + "enabled-item.name", "&#b347ff&lAFK " + name);
            config.set(base + "enabled-item.lore", defaultPointLore());
        }

        addToGuiPages(config, id);
        scheduleSave();
        invalidateCaches();
        return true;
    }

    public boolean unsetAfkWorld() {
        FileConfiguration config = plugin.getShardshopConfig();
        config.set("afk-world", "");
        scheduleSave();
        invalidateCaches();
        return true;
    }

    public boolean unsetAfkPoint(String name) {
        FileConfiguration config = plugin.getShardshopConfig();
        String id = name.toLowerCase(Locale.ROOT);
        if (config.getConfigurationSection("points." + id) == null) {
            return false;
        }
        config.set("points." + id, null);
        List<String> pages = new ArrayList<>(config.getStringList("gui.pages"));
        pages.remove(id);
        config.set("gui.pages", pages);
        scheduleSave();
        invalidateCaches();
        return true;
    }

    public int unsetAllAfk() {
        FileConfiguration config = plugin.getShardshopConfig();
        ConfigurationSection points = config.getConfigurationSection("points");
        int removed = points == null ? 0 : points.getKeys(false).size();
        config.set("afk-world", "");
        config.set("points", null);
        config.set("gui.pages", List.of());
        scheduleSave();
        invalidateCaches();
        return removed;
    }

    private void writeWorldTeleportPoint(Player player) {
        FileConfiguration config = plugin.getShardshopConfig();
        String base = "points.world.";
        Location location = player.getLocation();

        config.set(base + "enabled", true);
        config.set(base + "world-arena", true);
        config.set(base + "max-players", config.getInt(base + "max-players", 500));
        config.set(base + "location.world", location.getWorld().getName());
        config.set(base + "location.x", location.getX());
        config.set(base + "location.y", location.getY());
        config.set(base + "location.z", location.getZ());
        config.set(base + "location.yaw", location.getYaw());
        config.set(base + "location.pitch", location.getPitch());

        if (!config.contains(base + "enabled-item.material")) {
            config.set(base + "enabled-item.material", "AMETHYST_BLOCK");
            config.set(base + "enabled-item.name", "&#b347ff&lAFK World");
            config.set(base + "enabled-item.lore", defaultWorldPointLore());
        }

        List<String> pages = new ArrayList<>(config.getStringList("gui.pages"));
        pages.remove("world");
        pages.addFirst("world");
        config.set("gui.pages", pages);
    }

    private List<String> defaultPointLore() {
        return List.of(
                "&8Afk selector",
                "&8({players}/{max_players})",
                "&7",
                "&#b347ffInformation:",
                "&#EFEF22&#FFFFFFTeleport to this AFK area.",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to teleport"
        );
    }

    private List<String> defaultWorldPointLore() {
        return List.of(
                "&8Afk selector",
                "&8({players}/{max_players})",
                "&7",
                "&#b347ffInformation:",
                "&#EFEF22&#FFFFFFThe whole world is the AFK arena.",
                "&#EFEF22&#FFFFFFYou teleport here for entry.",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to teleport"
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
        plugin.getAsyncExecutor().debouncedSave("shardshop-config", () -> saveNow(plugin.getShardshopConfig()));
    }

    private void invalidateCaches() {
        if (plugin.getAfkTeleportService() != null) {
            plugin.getAfkTeleportService().rebuildCache();
        }
        if (plugin.getAfkZoneService() != null) {
            plugin.getAfkZoneService().reloadCache();
        }
    }

    private boolean saveNow(FileConfiguration config) {
        if (configFile == null) {
            configFile = new File(plugin.getDataFolder(), "utils/gameplay/shardshop.yml");
        }
        if (!(config instanceof YamlConfiguration yaml)) {
            return false;
        }
        try {
            yaml.save(configFile);
            return true;
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save shardshop config", exception);
            return false;
        }
    }
}
