package net.rarsmp.rarutils.rtp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

public final class RtpRegionSettings {

    private final String configPath;
    private final String worldName;
    private final String mode;
    private final int radius;
    private final double staticX;
    private final double staticY;
    private final double staticZ;
    private final float staticYaw;
    private final float staticPitch;
    private final String sendToType;
    private final String sendToTarget;
    private final String displayName;

    private RtpRegionSettings(String configPath, String worldName, String mode, int radius,
                              double staticX, double staticY, double staticZ, float staticYaw, float staticPitch,
                              String sendToType, String sendToTarget, String displayName) {
        this.configPath = configPath;
        this.worldName = worldName;
        this.mode = mode;
        this.radius = radius;
        this.staticX = staticX;
        this.staticY = staticY;
        this.staticZ = staticZ;
        this.staticYaw = staticYaw;
        this.staticPitch = staticPitch;
        this.sendToType = sendToType;
        this.sendToTarget = sendToTarget;
        this.displayName = displayName;
    }

    public static RtpRegionSettings fromConfig(FileConfiguration config, RtpTargetWorld type) {
        return fromPath(config, "gui.items." + type.configKey() + ".");
    }

    public static RtpRegionSettings fromRegionConfig(FileConfiguration config, String regionKey) {
        String prefix = config.getConfigurationSection("gui.items.overworld.cross-server-gui") != null
                ? "gui.items.overworld.cross-server-gui.regions."
                : "gui.items.overworld.sub-gui.regions.";
        return fromPath(config, prefix + regionKey + ".");
    }

    private static RtpRegionSettings fromPath(FileConfiguration config, String base) {
        ConfigurationSection section = config.getConfigurationSection(base.substring(0, base.length() - 1));
        if (section == null) {
            return null;
        }
        String world = section.getString("send-to.world", "world");
        String mode = section.getString("mode", "RANDOM");
        int radius = section.getInt("radius", 5000);
        double staticX = section.getDouble("static.x", 0.5D);
        double staticY = section.getDouble("static.y", 64.0D);
        double staticZ = section.getDouble("static.z", 0.5D);
        float staticYaw = (float) section.getDouble("static.yaw", 0.0D);
        float staticPitch = (float) section.getDouble("static.pitch", 0.0D);
        ConfigurationSection sendTo = section.getConfigurationSection("send-to");
        String crossType = sendTo != null
                ? sendTo.getString("type", sendTo.getString("TYPE", "WORLD"))
                : "WORLD";
        String crossTarget = sendTo != null
                ? sendTo.getString("target", sendTo.getString("TARGET", ""))
                : "";
        String name = section.getString("name", section.getString("display-name", "Region"));
        return new RtpRegionSettings(base, world, mode, radius, staticX, staticY, staticZ, staticYaw, staticPitch,
                crossType, crossTarget, stripColorCodes(name));
    }

    private static String stripColorCodes(String input) {
        if (input == null) {
            return "Region";
        }
        return input.replaceAll("(?i)(?:&#[0-9a-f]{6}|#[0-9a-f]{6}|&[0-9a-fklmnorx])", "").trim();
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

    public boolean isServerRtp() {
        return sendToType != null
                && sendToType.equalsIgnoreCase("SERVER")
                && sendToTarget != null
                && !sendToTarget.isBlank()
                && worldName != null
                && !worldName.isBlank();
    }

    public boolean isWorldRtp() {
        return sendToType == null
                || sendToType.isBlank()
                || sendToType.equalsIgnoreCase("WORLD");
    }

    /** @deprecated use {@link #isServerRtp()} */
    @Deprecated
    public boolean isCrossServerEnabled() {
        return isServerRtp();
    }

    public String getCrossServerTarget() {
        return sendToTarget;
    }

    public String getDisplayName(String fallbackKey) {
        if (displayName != null && !displayName.isBlank()) {
            return displayName;
        }
        return fallbackKey;
    }
}
