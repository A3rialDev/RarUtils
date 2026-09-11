package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ClearLagService {

    private final RarUtils plugin;
    private BukkitTask tickTask;
    private long nextClearAt;
    private boolean warnedSixty;
    private final Set<Integer> announcedCountdown = new HashSet<>();
    private Set<EntityType> excludedTypes = EnumSet.of(EntityType.PLAYER);

    public ClearLagService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        loadExcludedTypes();
        scheduleNextCycle();
        restartTask();
    }

    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        announcedCountdown.clear();
    }

    private void loadExcludedTypes() {
        excludedTypes = EnumSet.of(EntityType.PLAYER);
        FileConfiguration config = plugin.getClearLagConfig();
        for (String raw : config.getStringList("clear.exclude-types")) {
            try {
                excludedTypes.add(EntityType.valueOf(raw.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void scheduleNextCycle() {
        long intervalMs = plugin.getClearLagConfig().getLong("schedule.interval-seconds", 3600L) * 1000L;
        nextClearAt = System.currentTimeMillis() + intervalMs;
        warnedSixty = false;
        announcedCountdown.clear();
    }

    private void restartTask() {
        if (tickTask != null) {
            tickTask.cancel();
        }
        tickTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    private void tick() {
        long remainingMs = nextClearAt - System.currentTimeMillis();
        long remainingSeconds = (long) Math.ceil(remainingMs / 1000.0);

        FileConfiguration config = plugin.getClearLagConfig();
        long warnAt = config.getLong("schedule.warn-at-seconds", 60L);
        long countdownFrom = config.getLong("schedule.countdown-from-seconds", 5L);

        if (remainingSeconds == warnAt && !warnedSixty) {
            warnedSixty = true;
            broadcast(config.getString("messages.warn-60", "{prefix} &fAll entities will be cleared in &a60 &fseconds."));
        }

        if (remainingSeconds <= countdownFrom && remainingSeconds >= 1) {
            int second = (int) remainingSeconds;
            if (announcedCountdown.add(second)) {
                String body = config.getString("messages.countdown", "{prefix} &fClearing entities in &#55f629{seconds}s")
                        .replace("{seconds}", String.valueOf(second));
                broadcast(body);
            }
        }

        if (remainingMs <= 0) {
            int cleared = clearEntities();
            String body = config.getString("messages.complete", "{prefix} &fCleared &a{count} &fentities.")
                    .replace("{count}", String.valueOf(cleared));
            broadcast(body);
            scheduleNextCycle();
        }
    }

    private int clearEntities() {
        int cleared = 0;
        for (World world : targetWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Player) {
                    continue;
                }
                if (excludedTypes.contains(entity.getType())) {
                    continue;
                }
                entity.remove();
                cleared++;
            }
        }
        return cleared;
    }

    private List<World> targetWorlds() {
        FileConfiguration config = plugin.getClearLagConfig();
        List<String> configured = config.getStringList("worlds");
        if (configured.isEmpty() || configured.stream().anyMatch(value -> value.equalsIgnoreCase("all"))) {
            return Bukkit.getWorlds();
        }
        return configured.stream()
                .map(Bukkit::getWorld)
                .filter(world -> world != null)
                .toList();
    }

    private void broadcast(String body) {
        if (body == null || body.isBlank()) {
            return;
        }
        String prefix = plugin.getClearLagConfig().getString("prefix", "&#55f629&lCLEARLAG &#888888▶");
        String formatted = body.contains("{prefix}") ? body.replace("{prefix}", prefix) : prefix + " " + body;
        Bukkit.broadcast(TextUtil.parse(formatted));
    }
}
