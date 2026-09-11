package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.spawn.SpawnPoint;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class GuardDeathListener implements Listener {

    private final RarUtils plugin;

    public GuardDeathListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        Player player = event.getEntity();
        Location deathLocation = player.getLocation();
        GuardRegion region = guard.guardedAt(deathLocation);
        if (region == null || guard.bypasses(player, deathLocation)) {
            return;
        }

        event.setKeepInventory(false);
        event.setKeepLevel(false);
        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!plugin.getFeatureManager().isEnabled("guard")
                && !plugin.getFeatureManager().isEnabled("spawn")) {
            return;
        }
        Location spawn = resolveSpawnLocation();
        if (spawn != null) {
            event.setRespawnLocation(spawn);
        }
    }

    private Location resolveSpawnLocation() {
        FileConfiguration config = plugin.getSpawnConfig();
        if (config == null) {
            return null;
        }
        String defaultId = config.getString("default-spawn", "1");
        SpawnPoint point = SpawnPoint.fromConfig(config, defaultId);
        if (point != null && point.enabled()) {
            return point.location();
        }
        for (String id : config.getStringList("gui.pages")) {
            point = SpawnPoint.fromConfig(config, id);
            if (point != null && point.enabled()) {
                return point.location();
            }
        }
        var worlds = plugin.getServer().getWorlds();
        if (worlds.isEmpty()) {
            return null;
        }
        return worlds.getFirst().getSpawnLocation();
    }
}
