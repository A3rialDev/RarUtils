package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class AntiFreecamListener implements Listener {

    private final RarUtils plugin;
    private final AntiFreecamService service;

    public AntiFreecamListener(RarUtils plugin, AntiFreecamService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        service.clearTrackedChunks(player);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                service.applySecuritySettings(player);
            }
        }, 5L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        service.resetPlayerSettings(event.getPlayer());
        service.clearTrackedChunks(event.getPlayer());
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation != null) {
            obfuscation.unload(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        scheduleSecuritySettings(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        scheduleSecuritySettings(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRespawn(PlayerRespawnEvent event) {
        scheduleSecuritySettings(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null || SecurityUtil.bypasses(plugin, event.getPlayer())) {
            return;
        }
        if (event.getFrom().getChunk().getX() == event.getTo().getChunk().getX()
                && event.getFrom().getChunk().getZ() == event.getTo().getChunk().getZ()
                && event.getFrom().getWorld().equals(event.getTo().getWorld())) {
            return;
        }
        if (service.strictChunkLoadingEnabled()) {
            service.applyPlayerSettings(event.getPlayer());
            if (service.chunkUnloadOnLeaveEnabled()) {
                service.unloadDistantChunks(event.getPlayer());
            }
            service.resyncChunksAround(event.getPlayer());
            return;
        }
        if (service.viewClampEnabled()) {
            service.applyViewClamp(event.getPlayer());
        }
    }

    private void scheduleSecuritySettings(Player player) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                service.applySecuritySettings(player);
            }
        }, 2L);
    }
}
