package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public final class SpawnPlayerDecoyListener implements Listener {

    private final RarUtils plugin;

    public SpawnPlayerDecoyListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        SpawnPlayerDecoyService service = plugin.getSpawnPlayerDecoyService();
        if (service == null) {
            return;
        }
        Entity entity = event.getEntity();
        if (service.isDecoy(entity)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        SpawnPlayerDecoyService service = plugin.getSpawnPlayerDecoyService();
        if (service == null) {
            return;
        }
        service.refreshNameplatesFor(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        SpawnPlayerDecoyService service = plugin.getSpawnPlayerDecoyService();
        if (service == null) {
            return;
        }
        if (service.isDecoy(event.getEntity())) {
            event.setCancelled(true);
            event.getEntity().remove();
        }
    }
}
