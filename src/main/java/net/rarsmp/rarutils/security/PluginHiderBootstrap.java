package net.rarsmp.rarutils.security;

import com.github.retrooper.packetevents.PacketEvents;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

public final class PluginHiderBootstrap {

    private final RarUtils plugin;
    private final PluginHiderService service;
    private PluginHiderPacketListener packetListener;

    public PluginHiderBootstrap(RarUtils plugin, PluginHiderService service) {
        this.plugin = plugin;
        this.service = service;
    }

    public void start() {
        if (Bukkit.getPluginManager().getPlugin("PacketEvents") == null) {
            plugin.getLogger().warning("Plugin hider: install PacketEvents to block cheat-client plugin scans.");
            return;
        }
        packetListener = new PluginHiderPacketListener(service);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (packetListener != null && Bukkit.getPluginManager().getPlugin("PacketEvents") != null) {
                PacketEvents.getAPI().getEventManager().registerListener(packetListener);
            }
        }, 1L);
    }

    public void stop() {
        if (packetListener != null && Bukkit.getPluginManager().getPlugin("PacketEvents") != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
        }
        packetListener = null;
    }
}
