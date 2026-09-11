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
    private final String sendToProxy;
    private final String displayName;
    private final String spawnPointId;

    private RtpRegionSettings(String configPath, String worldName, String mode, int radius,
                              double staticX, double staticY, double staticZ, float staticYaw, float staticPitch,
                              String sendToType, String sendToTarget, String sendToProxy, String displayName,
                              String spawnPointId) {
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
        this.sendToProxy = sendToProxy;
        this.displayName = displayName;
        this.spawnPointId = spawnPointId;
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
        // Velocity/Bungee server name used for the actual proxy transfer. Falls
        // back to target, which is the RarUtils cross-server.server-name and is
        // often different from the proxy's registered name.
        String crossProxy = sendTo != null
                ? sendTo.getString("proxy", sendTo.getString("PROXY", crossTarget))
                : crossTarget;
        String name = section.getString("name", section.getString("display-name", "Region"));
        String spawnPoint = section.getString("spawn-point", "");
        if (spawnPoint.isBlank() && "SPAWN_POINT".equalsIgnoreCase(mode)) {
            spawnPoint = "1";
        }
        return new RtpRegionSettings(base, world, mode, radius, staticX, staticY, staticZ, staticYaw, staticPitch,
                crossType, crossTarget, crossProxy, stripColorCodes(name), spawnPoint);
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
        return !isSpawnPointMode() && "STATIC".equalsIgnoreCase(mode);
    }

    public boolean isSpawnPointMode() {
        return spawnPointId != null && !spawnPointId.isBlank();
    }

    public String getSpawnPointId() {
        return spawnPointId;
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

    /** The proxy (Velocity/Bungee) server name to send the player to. */
    public String getCrossServerProxyTarget() {
        return sendToProxy == null || sendToProxy.isBlank() ? sendToTarget : sendToProxy;
    }

    public String getDisplayName(String fallbackKey) {
        if (displayName != null && !displayName.isBlank()) {
            return displayName;
        }
        return fallbackKey;
    }
}
