package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerStatsListener implements Listener {

    private final RarUtils plugin;

    public PlayerStatsListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getPlayerStatsService().loadPlayer(event.getPlayer());
        if (plugin.getPeakPlayerService() != null) {
            plugin.getPeakPlayerService().recordOnlineCount();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getPlayerStatsService().unloadPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null) {
            return;
        }
        if (entity instanceof Player victim) {
            int streak = plugin.getPlayerStatsService().recordPlayerKill(killer);
            plugin.getPlayerStatsService().recordDeath(victim);
            if (plugin.getKillstreakService() != null) {
                plugin.getKillstreakService().handleKill(killer, streak);
            }
        } else {
            plugin.getPlayerStatsService().recordMobKill(killer);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        plugin.getPlayerStatsService().recordBlockBroken(event.getPlayer());
    }
}
