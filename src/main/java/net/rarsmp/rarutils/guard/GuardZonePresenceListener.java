package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.nametag.NameTagService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class GuardZonePresenceListener implements Listener {

    private final RarUtils plugin;

    public GuardZonePresenceListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        refresh(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        refresh(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getAfkZoneService() != null) {
            plugin.getAfkZoneService().clear(event.getPlayer());
        }
    }

    private void refresh(Player player) {
        if (plugin.getNameTagService() instanceof NameTagService nameTagService) {
            nameTagService.refreshSelfVisibility(player);
        }
        if (plugin.getRtpZoneService() != null) {
            plugin.getRtpZoneService().refreshPresence(player);
        }
        if (plugin.getAfkZoneService() != null) {
            plugin.getAfkZoneService().refresh(player);
        }
    }
}
