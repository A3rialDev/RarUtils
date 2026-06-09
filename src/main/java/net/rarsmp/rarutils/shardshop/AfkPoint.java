package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class AfkPoint {

    private static final double NEARBY_RADIUS = 64.0;

    private final String id;
    private final boolean enabled;
    private final boolean worldArena;
    private final int maxPlayers;
    private final Location location;

    private AfkPoint(String id, boolean enabled, boolean worldArena, int maxPlayers, Location location) {
        this.id = id;
        this.enabled = enabled;
        this.worldArena = worldArena;
        this.maxPlayers = maxPlayers;
        this.location = location;
    }

    public static AfkPoint fromConfig(FileConfiguration config, String id) {
        ConfigurationSection section = config.getConfigurationSection("points." + id);
        if (section == null) {
            return null;
        }
        ConfigurationSection locSection = section.getConfigurationSection("location");
        if (locSection == null) {
            return null;
        }
        var world = Bukkit.getWorld(locSection.getString("world", "world"));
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
        return new AfkPoint(
                id,
                section.getBoolean("enabled", true),
                section.getBoolean("world-arena", false),
                section.getInt("max-players", 500),
                location
        );
    }

    public String id() {
        return id;
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean worldArena() {
        return worldArena;
    }

    public int maxPlayers() {
        return maxPlayers;
    }

    public Location location() {
        return location.clone();
    }

    public int arenaPlayers(RarUtils plugin) {
        if (location.getWorld() == null) {
            return 0;
        }
        if (worldArena) {
            int count = 0;
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (plugin.getAfkZoneService().isInAfkZone(player)) {
                    count++;
                }
            }
            return count;
        }

        int count = 0;
        for (Player player : location.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(location) <= NEARBY_RADIUS * NEARBY_RADIUS
                    && plugin.getAfkZoneService().isInAfkZone(player)) {
                count++;
            }
        }
        return count;
    }

    public boolean isFull(RarUtils plugin) {
        return arenaPlayers(plugin) >= maxPlayers;
    }
}
