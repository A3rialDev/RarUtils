package net.rarsmp.rarutils.rtp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

public final class RtpRegionSettings {

    private final String worldName;
    private final String mode;
    private final int radius;
    private final double staticX;
    private final double staticY;
    private final double staticZ;
    private final float staticYaw;
    private final float staticPitch;
    private final String crossServerType;
    private final String crossServerTarget;

    private RtpRegionSettings(String worldName, String mode, int radius,
                              double staticX, double staticY, double staticZ, float staticYaw, float staticPitch,
                              String crossServerType, String crossServerTarget) {
        this.worldName = worldName;
        this.mode = mode;
        this.radius = radius;
        this.staticX = staticX;
        this.staticY = staticY;
        this.staticZ = staticZ;
        this.staticYaw = staticYaw;
        this.staticPitch = staticPitch;
        this.crossServerType = crossServerType;
        this.crossServerTarget = crossServerTarget;
    }

    public static RtpRegionSettings fromConfig(FileConfiguration config, RtpTargetWorld type) {
        String base = "gui.items." + type.configKey() + ".";
        String world = config.getString(base + "send-to.world", defaultWorld(type));
        String mode = config.getString(base + "mode", "RANDOM");
        int radius = config.getInt(base + "radius", defaultRadius(type));
        double staticX = config.getDouble(base + "static.x", 0.5D);
        double staticY = config.getDouble(base + "static.y", 64.0D);
        double staticZ = config.getDouble(base + "static.z", 0.5D);
        float staticYaw = (float) config.getDouble(base + "static.yaw", 0.0D);
        float staticPitch = (float) config.getDouble(base + "static.pitch", 0.0D);
        String crossType = config.getString(base + "send-to.type", config.getString(base + "send-to.TYPE", "WORLD"));
        String crossTarget = config.getString(base + "send-to.target", config.getString(base + "send-to.TARGET", ""));
        return new RtpRegionSettings(world, mode, radius, staticX, staticY, staticZ, staticYaw, staticPitch, crossType, crossTarget);
    }

    private static String defaultWorld(RtpTargetWorld type) {
        return switch (type) {
            case NETHER -> "world_nether";
            case END -> "world_the_end";
            case SPAWN, OVERWORLD -> "world";
        };
    }

    private static int defaultRadius(RtpTargetWorld type) {
        return switch (type) {
            case NETHER -> 2000;
            case END -> 3000;
            case SPAWN -> 0;
            case OVERWORLD -> 5000;
        };
    }

    public String getWorldName() {
        return worldName;
    }

    public int getRadius() {
        return radius;
    }

    public boolean isStaticMode() {
        return "STATIC".equalsIgnoreCase(mode);
    }

    public Location toStaticLocation() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world, staticX, staticY, staticZ, staticYaw, staticPitch);
    }

    public boolean isCrossServerEnabled() {
        return crossServerType != null
                && crossServerType.equalsIgnoreCase("SERVER-WORLD")
                && crossServerTarget != null
                && !crossServerTarget.isEmpty();
    }
}
