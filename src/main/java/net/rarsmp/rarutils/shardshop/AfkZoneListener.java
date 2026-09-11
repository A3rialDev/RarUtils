package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class AfkZoneListener implements Listener {

    private final RarUtils plugin;

    public AfkZoneListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (TeleportMovement.isOnlyVerticalOrLook(event)) {
            return;
        }
        if (!plugin.getAfkZoneService().shouldRecheckOnMove(event.getFrom(), event.getTo())) {
            return;
        }
        plugin.getAfkZoneService().refresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        plugin.getAfkZoneService().refresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.getAfkZoneService().refresh(player));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getAfkZoneService().clear(event.getPlayer());
    }
}
