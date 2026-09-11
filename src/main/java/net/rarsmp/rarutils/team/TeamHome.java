package net.rarsmp.rarutils.team;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public record TeamHome(
        String world,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
) {

    public static TeamHome fromLocation(Location location) {
        return new TeamHome(
                location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch()
        );
    }

    public Location toLocation() {
        World loaded = Bukkit.getWorld(world);
        if (loaded == null) {
            return null;
        }
        return new Location(loaded, x, y, z, yaw, pitch);
    }
}
