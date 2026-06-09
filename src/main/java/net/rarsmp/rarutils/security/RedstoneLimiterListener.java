package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Chunk;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class RedstoneLimiterListener implements Listener {

    private final RarUtils plugin;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();
    private long windowStart = System.currentTimeMillis();

    public RedstoneLimiterListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRedstone(BlockRedstoneEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("redstone-limiter.enabled", true)) {
            return;
        }
        if (isOverLimit(event.getBlock().getChunk(), 1)) {
            event.setNewCurrent(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("redstone-limiter.enabled", true)) {
            return;
        }
        if (isOverLimit(event.getBlock().getChunk(), event.getBlocks().size())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!plugin.getSecurityConfig().getBoolean("redstone-limiter.enabled", true)) {
            return;
        }
        if (isOverLimit(event.getBlock().getChunk(), event.getBlocks().size())) {
            event.setCancelled(true);
        }
    }

    private boolean isOverLimit(Chunk chunk, int amount) {
        rotateWindowIfNeeded();
        int limit = plugin.getSecurityConfig().getInt("redstone-limiter.max-updates-per-chunk-per-second", 120);
        String key = chunk.getWorld().getName() + ":" + chunk.getX() + ":" + chunk.getZ();
        WindowCounter counter = counters.computeIfAbsent(key, ignored -> new WindowCounter());
        counter.count += Math.max(1, amount);
        return counter.count > limit;
    }

    private void rotateWindowIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - windowStart >= 1000L) {
            counters.clear();
            windowStart = now;
        }
    }

    private static final class WindowCounter {
        private int count;
    }
}
