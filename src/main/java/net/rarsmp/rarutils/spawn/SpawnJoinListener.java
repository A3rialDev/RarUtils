package net.rarsmp.rarutils.spawn;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.AfkZoneService;
import net.rarsmp.rarutils.service.SpawnTeleportService;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single join coordinator: first join, optional rejoin-to-spawn, and AFK-world rejoin handling.
 */
public final class SpawnJoinListener implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, Long> lastQuitAt = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> quitInAfk = new ConcurrentHashMap<>();

    public SpawnJoinListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        lastQuitAt.put(uuid, System.currentTimeMillis());

        AfkZoneService zone = plugin.getAfkZoneService();
        if (zone != null) {
            boolean inAfk = zone.wasInZone(player) || zone.isInConfiguredAfkWorld(player.getLocation());
            quitInAfk.put(uuid, inAfk);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        SpawnTeleportService spawn = plugin.getSpawnTeleportService();
        if (spawn == null) {
            return;
        }

        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        FileConfiguration config = plugin.getSpawnConfig();
        long delay = Math.max(1L, config.getLong("join.delay-ticks", 1L));
        boolean firstJoin = !player.hasPlayedBefore();
        boolean wasAfk = Boolean.TRUE.equals(quitInAfk.remove(uuid));
        Long quitAt = lastQuitAt.remove(uuid);

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }

            if (shouldTeleportToSpawn(player, config, firstJoin, wasAfk, quitAt)) {
                Location destination = spawn.defaultSpawnLocation();
                if (destination != null && destination.getWorld() != null) {
                    player.teleportAsync(destination);
                }
            }
        }, delay);
    }

    private boolean shouldTeleportToSpawn(Player player, FileConfiguration config, boolean firstJoin,
                                          boolean wasAfk, Long quitAt) {
        if (firstJoin) {
            return true;
        }

        AfkZoneService zone = plugin.getAfkZoneService();
        if (zone != null) {
            boolean nowInAfkWorld = zone.isInConfiguredAfkWorld(player.getLocation());
            if (wasAfk || nowInAfkWorld) {
                return true;
            }
        }

        if (!config.getBoolean("join.teleport-on-rejoin", false)) {
            return false;
        }

        if (quitAt != null) {
            int graceMinutes = Math.max(0, config.getInt("join.rejoin-grace-minutes", 10));
            long graceMs = graceMinutes * 60_000L;
            if (System.currentTimeMillis() - quitAt < graceMs) {
                return false;
            }
        }
        return true;
    }
}
