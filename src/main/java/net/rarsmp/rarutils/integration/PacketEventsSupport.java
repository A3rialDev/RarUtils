package net.rarsmp.rarutils.integration;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public final class PacketEventsSupport {

    private PacketEventsSupport() {
    }

    public static boolean isInstalled() {
        return plugin() != null;
    }

    public static Plugin plugin() {
        Plugin packetEvents = Bukkit.getPluginManager().getPlugin("packetevents");
        if (packetEvents != null) {
            return packetEvents;
        }
        return Bukkit.getPluginManager().getPlugin("PacketEvents");
    }

    public static boolean isOnClasspath() {
        if (!isInstalled()) {
            return false;
        }
        try {
            Class.forName("com.github.retrooper.packetevents.PacketEvents");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }
}
