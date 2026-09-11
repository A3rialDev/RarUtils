package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.FlyService;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.scheduler.BukkitTask;

public final class FlyEnforcerListener implements Listener {

    private final RarUtils plugin;
    private BukkitTask enforceTask;

    public FlyEnforcerListener(RarUtils plugin) {
        this.plugin = plugin;
        enforceTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::enforceAll, 40L, 40L);
    }

    public void shutdown() {
        if (enforceTask != null) {
            enforceTask.cancel();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> enforce(event.getPlayer()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // no-op; persisted state stays in FlyService
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            FlyService fly = plugin.getFlyService();
            if (fly != null) {
                fly.onGamemodeChange(event.getPlayer());
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return;
        }
        if (plugin.getGuardDoubleJumpListener() != null
                && plugin.getGuardDoubleJumpListener().shouldBypassFlyEnforcer(player)) {
            return;
        }
        FlyService fly = plugin.getFlyService();
        if (fly == null) {
            event.setCancelled(true);
            player.setFlying(false);
            player.setAllowFlight(false);
            return;
        }
        if (fly.hasGrant(player.getUniqueId()) && fly.isToggledOn(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        fly.disableFlight(player);
    }

    private void enforceAll() {
        FlyService fly = plugin.getFlyService();
        if (fly == null) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            enforce(player);
        }
    }

    private void enforce(Player player) {
        FlyService fly = plugin.getFlyService();
        if (fly != null) {
            fly.enforce(player);
        }
    }
}
