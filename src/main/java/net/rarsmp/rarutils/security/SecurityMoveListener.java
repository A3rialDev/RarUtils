package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

public final class SecurityMoveListener implements Listener {

    private final RarUtils plugin;

    public SecurityMoveListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (plugin.getObfuscationService() == null) {
            return;
        }
        if (event.getTo() == null) {
            return;
        }
        Player player = event.getPlayer();
        Chunk from = event.getFrom().getChunk();
        Chunk to = event.getTo().getChunk();
        if (from.getX() != to.getX() || from.getZ() != to.getZ()
                || !from.getWorld().equals(to.getWorld())) {
            plugin.getObfuscationService().onPlayerChunkChange(player);
            return;
        }
        if (event.getFrom().getX() != event.getTo().getX()
                || event.getFrom().getY() != event.getTo().getY()
                || event.getFrom().getZ() != event.getTo().getZ()) {
            plugin.getObfuscationService().onPlayerMoved(player);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.getObfuscationService() != null) {
            plugin.getServer().getScheduler().runTaskLater(
                    plugin, () -> plugin.getObfuscationService().markVisited(event.getPlayer()), 20L);
        }
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        if (plugin.getObfuscationService() != null) {
            plugin.getObfuscationService().invalidateChunk(event.getChunk());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getObfuscationService() != null) {
            plugin.getObfuscationService().unload(event.getPlayer());
        }
    }
}
