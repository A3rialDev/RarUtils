package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class DuelSpectatorListener implements Listener {

    private final RarUtils plugin;

    public DuelSpectatorListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        DuelSpectatorService service = plugin.getDuelSpectatorService();
        if (service == null) {
            return;
        }
        if (service.shouldBlockGamemodeChange(event.getPlayer(), event.getNewGameMode())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        DuelSpectatorService service = plugin.getDuelSpectatorService();
        if (service != null) {
            service.onRespawn(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        DuelSpectatorService service = plugin.getDuelSpectatorService();
        if (service == null || !service.isDuelSpectator(event.getPlayer().getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> service.reapplySpectatorIfNeeded(event.getPlayer()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        DuelSpectatorService service = plugin.getDuelSpectatorService();
        if (service == null || !service.isDuelSpectator(event.getPlayer().getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> service.reapplySpectatorIfNeeded(event.getPlayer()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        DuelSpectatorService service = plugin.getDuelSpectatorService();
        if (service != null) {
            service.cleanupPlayer(event.getPlayer().getUniqueId());
        }
    }
}
