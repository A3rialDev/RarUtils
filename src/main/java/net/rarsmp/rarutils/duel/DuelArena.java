package net.rarsmp.rarutils.duel;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

public record DuelArena(
        String name,
        String worldName,
        double pos1X, double pos1Y, double pos1Z, float pos1Yaw, float pos1Pitch,
        double pos2X, double pos2Y, double pos2Z, float pos2Yaw, float pos2Pitch,
        String regionLabel,
        String biomeLabel,
        boolean pos1Set,
        boolean pos2Set
) {

    public boolean isReady() {
        return worldName != null && !worldName.isBlank() && pos1Set && pos2Set;
    }

    public Location pos1() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world, pos1X, pos1Y, pos1Z, pos1Yaw, pos1Pitch);
    }

    public Location pos2() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world, pos2X, pos2Y, pos2Z, pos2Yaw, pos2Pitch);
    }

    public String displayRegion() {
        return regionLabel != null && !regionLabel.isBlank() ? regionLabel : name;
    }

    public static DuelArena fromSection(String name, ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        return new DuelArena(
                name,
                section.getString("world", ""),
                section.getDouble("pos1.x"), section.getDouble("pos1.y"), section.getDouble("pos1.z"),
                (float) section.getDouble("pos1.yaw"), (float) section.getDouble("pos1.pitch"),
                section.getDouble("pos2.x"), section.getDouble("pos2.y"), section.getDouble("pos2.z"),
                (float) section.getDouble("pos2.yaw"), (float) section.getDouble("pos2.pitch"),
                section.getString("region-label", name),
                section.getString("biome-label", ""),
                section.getBoolean("pos1-set", hasLegacyPosition(section, "pos1")),
                section.getBoolean("pos2-set", hasLegacyPosition(section, "pos2"))
        );
    }

    private static boolean hasLegacyPosition(ConfigurationSection section, String prefix) {
        return section.contains(prefix + ".x")
                || section.contains(prefix + ".y")
                || section.contains(prefix + ".z");
    }

    public void write(ConfigurationSection section) {
        section.set("world", worldName);
        section.set("pos1.x", pos1X);
        section.set("pos1.y", pos1Y);
        section.set("pos1.z", pos1Z);
        section.set("pos1.yaw", pos1Yaw);
        section.set("pos1.pitch", pos1Pitch);
        section.set("pos2.x", pos2X);
        section.set("pos2.y", pos2Y);
        section.set("pos2.z", pos2Z);
        section.set("pos2.yaw", pos2Yaw);
        section.set("pos2.pitch", pos2Pitch);
        section.set("region-label", regionLabel);
        section.set("biome-label", biomeLabel);
        section.set("pos1-set", pos1Set);
        section.set("pos2-set", pos2Set);
    }
}
