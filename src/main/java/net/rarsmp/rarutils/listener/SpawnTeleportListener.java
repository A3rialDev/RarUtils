package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.SpawnTeleportService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public final class SpawnTeleportListener implements Listener {

    private final RarUtils plugin;

    public SpawnTeleportListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        SpawnTeleportService spawn = plugin.getSpawnTeleportService();
        if (spawn == null) {
            return;
        }
        Player player = event.getEntity();
        if (spawn.isTeleporting(player)) {
            spawn.cancelTeleport(player, false);
        }
    }
}
