package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public final class SecurityProtectionListener implements Listener {

    private final RarUtils plugin;
    private final ObfuscationService obfuscationService;

    public SecurityProtectionListener(RarUtils plugin, ObfuscationService obfuscationService) {
        this.plugin = plugin;
        this.obfuscationService = obfuscationService;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isProtected(event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (isProtected(event.getBlock().getX(), event.getBlock().getY(), event.getBlock().getZ(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) {
            return;
        }
        if (isProtected(event.getClickedBlock().getX(), event.getClickedBlock().getY(), event.getClickedBlock().getZ(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFrameBreak(HangingBreakByEntityEvent event) {
        if (!(event.getRemover() instanceof org.bukkit.entity.Player player)) {
            return;
        }
        Entity entity = event.getEntity();
        if (isProtected(entity.getLocation().getBlockX(), entity.getLocation().getBlockY(), entity.getLocation().getBlockZ(), player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFrameDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof org.bukkit.entity.Player player)) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof org.bukkit.entity.Hanging) {
            if (isProtected(entity.getLocation().getBlockX(), entity.getLocation().getBlockY(), entity.getLocation().getBlockZ(), player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        obfuscationService.unload(event.getPlayer());
    }

    private boolean isProtected(int x, int y, int z, org.bukkit.entity.Player player) {
        if (SecurityUtil.bypasses(plugin, player)) {
            return false;
        }
        SpawnStashService stashService = plugin.getSpawnStashService();
        return stashService != null && stashService.getRepository().isProtectedBlock(player.getWorld().getName(), x, y, z);
    }
}
