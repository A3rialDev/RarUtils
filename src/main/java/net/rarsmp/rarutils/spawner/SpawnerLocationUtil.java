package net.rarsmp.rarutils.spawner;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public final class SpawnerLocationUtil {

    private SpawnerLocationUtil() {
    }

    public static String key(Location location) {
        return location.getWorld().getName() + ";" + location.getBlockX() + ";"
                + location.getBlockY() + ";" + location.getBlockZ();
    }

    public static Location parse(String key, World fallbackWorld) {
        String[] parts = key.split(";");
        if (parts.length != 4) {
            return null;
        }
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) {
            world = fallbackWorld;
        }
        if (world == null) {
            return null;
        }
        try {
            return new Location(world, Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
