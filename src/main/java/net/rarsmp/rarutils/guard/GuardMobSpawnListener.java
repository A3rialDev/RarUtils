package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

public final class GuardMobSpawnListener implements Listener {

    private final RarUtils plugin;

    public GuardMobSpawnListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null || guard.mobSpawningAllowed(event.getLocation())) {
            return;
        }
        if (shouldBlock(event.getSpawnReason())) {
            event.setCancelled(true);
        }
    }

    private static boolean shouldBlock(CreatureSpawnEvent.SpawnReason reason) {
        return switch (reason) {
            case NATURAL, CHUNK_GEN, JOCKEY, MOUNT, PATROL, RAID, REINFORCEMENTS, TRAP,
                 VILLAGE_DEFENSE, VILLAGE_INVASION, SILVERFISH_BLOCK, SPAWNER -> true;
            default -> false;
        };
    }
}
