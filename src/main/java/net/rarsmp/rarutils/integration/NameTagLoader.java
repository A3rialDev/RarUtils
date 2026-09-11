package net.rarsmp.rarutils.integration;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

import java.util.logging.Level;

public final class NameTagLoader {

    private NameTagLoader() {
    }

    public static NameTagHandle create(RarUtils plugin) {
        if (!PacketEventsSupport.isOnClasspath()) {
            if (PacketEventsSupport.isInstalled()) {
                plugin.getLogger().warning(
                        "Nametags disabled — PacketEvents is installed but not on classpath. "
                                + "Restart the server after updating RarUtils.");
            } else {
                plugin.getLogger().warning(
                        "Nametags disabled — install PacketEvents and restart, or set features.nametags to false.");
            }
            return null;
        }
        try {
            Class<?> clazz = Class.forName("net.rarsmp.rarutils.nametag.NameTagService");
            return (NameTagHandle) clazz.getConstructor(RarUtils.class).newInstance(plugin);
        } catch (Throwable ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load nametags", ex);
            return null;
        }
    }
}
