package net.rarsmp.rarutils.spawn;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class SpawnPoint {

    private final String id;
    private final boolean enabled;
    private final int maxPlayers;
    private final Location location;

    private SpawnPoint(String id, boolean enabled, int maxPlayers, Location location) {
        this.id = id;
        this.enabled = enabled;
        this.maxPlayers = maxPlayers;
        this.location = location;
    }

    public static SpawnPoint fromConfig(FileConfiguration config, String id) {
        ConfigurationSection section = config.getConfigurationSection("points." + id);
        if (section == null) {
            return null;
        }
        ConfigurationSection locSection = section.getConfigurationSection("location");
        if (locSection == null) {
            return null;
        }
        String worldName = locSection.getString("world", "world");
        var world = resolveWorld(worldName);
        if (world == null) {
            return null;
        }
        Location location = new Location(
                world,
                locSection.getDouble("x", 0.5),
                locSection.getDouble("y", 64.0),
                locSection.getDouble("z", 0.5),
                (float) locSection.getDouble("yaw", 0.0),
                (float) locSection.getDouble("pitch", 0.0)
        );
        return new SpawnPoint(
                id,
                section.getBoolean("enabled", true),
                section.getInt("max-players", 100),
                location
        );
    }

    public String id() {
        return id;
    }

    public boolean enabled() {
        return enabled;
    }

    public int maxPlayers() {
        return maxPlayers;
    }

    public Location location() {
        return location.clone();
    }

    public int nearbyPlayers(double radius) {
        if (location.getWorld() == null) {
            return 0;
        }
        int count = 0;
        for (Player player : location.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(location) <= radius * radius) {
                count++;
            }
        }
        return count;
    }

    public boolean isFull(double radius) {
        return nearbyPlayers(radius) >= maxPlayers;
    }

    private static org.bukkit.World resolveWorld(String worldName) {
        if (worldName == null || worldName.isBlank()) {
            return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst();
        }
        org.bukkit.World world = Bukkit.getWorld(worldName);
        if (world != null) {
            return world;
        }
        for (org.bukkit.World candidate : Bukkit.getWorlds()) {
            if (candidate.getName().equalsIgnoreCase(worldName)) {
                return candidate;
            }
        }
        return null;
    }
}
