package net.rarsmp.rarutils.security;

import com.github.retrooper.packetevents.PacketEvents;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

public final class AntiFreecamBootstrap {

    private final RarUtils plugin;
    private final AntiFreecamService service;
    private AntiFreecamPacketListener packetListener;

    public AntiFreecamBootstrap(RarUtils plugin, AntiFreecamService service) {
        this.plugin = plugin;
        this.service = service;
    }

    public void start() {
        if (!service.strictChunkLoadingEnabled()) {
            return;
        }
        if (Bukkit.getPluginManager().getPlugin("PacketEvents") == null) {
            plugin.getLogger().warning(
                    "Anti-freecam strict chunk loading: install PacketEvents to block chunk packets outside your radius.");
            return;
        }
        packetListener = new AntiFreecamPacketListener(service);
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
