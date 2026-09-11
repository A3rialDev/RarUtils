package net.rarsmp.rarutils.security;

import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldLoadEvent;

public final class SecurityMoveListener implements Listener {

    private final RarUtils plugin;

    public SecurityMoveListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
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
            obfuscation.restoreMasksOutsideVerticalRange(player);
            if (obfuscation.isPlayerAerial(player)) {
                obfuscation.restoreAerialView(player);
            } else {
                obfuscation.onPlayerChunkChange(player);
            }
            return;
        }
        if (event.getFrom().getX() != event.getTo().getX()
                || event.getFrom().getY() != event.getTo().getY()
                || event.getFrom().getZ() != event.getTo().getZ()) {
            if (event.getFrom().getBlockY() != event.getTo().getBlockY()) {
                obfuscation.restoreMasksOutsideVerticalRange(player);
            }
            if (obfuscation.isPlayerAerial(player)) {
                obfuscation.restoreAerialView(player);
            } else {
                obfuscation.restoreSurfaceStructures(player);
                obfuscation.onPlayerMoved(player);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.invalidateChunk(event.getBlock().getChunk());
        obfuscation.refreshNearBlock(event.getPlayer(), event.getBlock());
        obfuscation.onPlayerMoved(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.invalidateChunk(event.getBlock().getChunk());
        obfuscation.refreshNearBlock(event.getPlayer(), event.getBlock());
        obfuscation.onPlayerMoved(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.refreshLoadedChunks(event.getPlayer());
    }


    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerChunkLoad(PlayerChunkLoadEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.onPlayerChunkLoaded(event.getPlayer(), event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerChunkUnload(PlayerChunkUnloadEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.onPlayerChunkUnloaded(event.getPlayer(), event.getChunk());
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (plugin.getObfuscationService() == null) {
            return;
        }
        PaperAntiXrayDisabler.enableForWorld(plugin, event.getWorld());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.invalidateChunk(event.getChunk());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        if (obfuscation == null) {
            return;
        }
        obfuscation.unload(event.getPlayer());
    }
}
