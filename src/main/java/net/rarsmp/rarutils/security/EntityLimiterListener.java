package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.scheduler.BukkitTask;

public final class EntityLimiterListener implements Listener {

    private final RarUtils plugin;
    private BukkitTask cleanupTask;

    public EntityLimiterListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        int interval = plugin.getSecurityConfig().getInt("entity-limiter.cleanup-interval-ticks", 200);
        cleanupTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::cleanupItems, interval, interval);
    }

    public void stop() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("entity-limiter.enabled", true)) {
            return;
        }
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) {
            return;
        }
        Chunk chunk = event.getLocation().getChunk();
        int limit = plugin.getSecurityConfig().getInt("entity-limiter.max-entities-per-chunk", 48);
        if (countEntities(chunk) >= limit) {
            event.setCancelled(true);
        }
    }

    private void cleanupItems() {
        if (plugin.getObfuscationService() != null) {
            plugin.getObfuscationService().cleanupEntityItemsBatch();
            return;
        }
        cleanupItemsLegacy();
    }

    private void cleanupItemsLegacy() {
        if (!plugin.getSecurityConfig().getBoolean("entity-limiter.enabled", true)) {
            return;
        }
        int itemLimit = plugin.getSecurityConfig().getInt("entity-limiter.max-items-per-chunk", 24);
        int batchSize = Math.max(8, plugin.getSecurityConfig().getInt("entity-limiter.cleanup-chunks-per-tick", 32));
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            Chunk[] chunks = world.getLoadedChunks();
            if (chunks.length == 0) {
                continue;
            }
            int end = Math.min(batchSize, chunks.length);
            for (int i = 0; i < end; i++) {
                Chunk chunk = chunks[i % chunks.length];
                cleanupChunkItems(chunk, itemLimit);
            }
        }
    }

    private void cleanupChunkItems(Chunk chunk, int itemLimit) {
        int items = 0;
        for (Entity entity : chunk.getEntities()) {
            if (entity instanceof Item) {
                items++;
            }
        }
        if (items <= itemLimit) {
            return;
        }
        int removed = 0;
        int target = items - itemLimit;
        for (Entity entity : chunk.getEntities()) {
            if (entity instanceof Item) {
                entity.remove();
                removed++;
                if (removed >= target) {
                    break;
                }
            }
        }
    }

    public boolean isEntityLimitReached(Chunk chunk) {
        if (!plugin.getSecurityConfig().getBoolean("entity-limiter.enabled", true)) {
            return false;
        }
        int limit = plugin.getSecurityConfig().getInt("entity-limiter.max-entities-per-chunk", 48);
        return countEntities(chunk) >= limit;
    }

    private int countEntities(Chunk chunk) {
        int count = 0;
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof Item)) {
                count++;
            }
        }
        return count;
    }
}
