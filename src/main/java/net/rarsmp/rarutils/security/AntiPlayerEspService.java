package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.VanishService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hides other players from a viewer when they are behind walls — blocks player ESP / tracers.
 */
public final class AntiPlayerEspService {

    private final RarUtils plugin;
    private final Map<UUID, Set<UUID>> hiddenFromViewer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastRefreshMs = new ConcurrentHashMap<>();
    private BukkitTask sweepTask;

    public AntiPlayerEspService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!enabled()) {
            return;
        }
        int interval = Math.max(5, plugin.getSecurityConfig().getInt("anti-esp.player.refresh-ticks", 10));
        sweepTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshAllOnline, interval, interval);
    }

    public void stop() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            revealAll(viewer);
        }
        hiddenFromViewer.clear();
        lastRefreshMs.clear();
    }

    public boolean enabled() {
        FileConfiguration config = plugin.getSecurityConfig();
        return config.getBoolean("anti-esp.enabled", true)
                && config.getBoolean("anti-esp.player.enabled", true);
    }

    public void refreshAllOnline() {
        if (!enabled()) {
            return;
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            refreshViewer(viewer, false);
        }
    }

    public void refreshViewer(Player viewer) {
        refreshViewer(viewer, true);
    }

    private void refreshViewer(Player viewer, boolean throttle) {
        if (!enabled() || viewer == null || !viewer.isOnline()) {
            return;
        }
        if (shouldBypass(viewer)) {
            revealAll(viewer);
            return;
        }
        if (throttle) {
            long minInterval = Math.max(50L, plugin.getSecurityConfig().getLong("anti-esp.player.min-refresh-ms", 200L));
            long now = System.currentTimeMillis();
            Long previous = lastRefreshMs.get(viewer.getUniqueId());
            if (previous != null && now - previous < minInterval) {
                return;
            }
            lastRefreshMs.put(viewer.getUniqueId(), now);
        }

        FileConfiguration config = plugin.getSecurityConfig();
        double revealDistance = Math.max(8.0, config.getDouble("anti-esp.player.reveal-distance", 64.0));
        double revealDistanceSq = revealDistance * revealDistance;
        double closeDistance = Math.max(1.5, config.getDouble("anti-esp.player.close-distance", 3.0));
        boolean requireLineOfSight = config.getBoolean("anti-esp.player.require-line-of-sight", true);
        VanishService vanish = plugin.getVanishService();

        Set<UUID> currentlyHidden = hiddenFromViewer.computeIfAbsent(viewer.getUniqueId(), ignored -> new HashSet<>());
        Set<UUID> nextHidden = new HashSet<>();

        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.equals(viewer)) {
                continue;
            }
            if (!viewer.getWorld().equals(target.getWorld())) {
                nextHidden.add(target.getUniqueId());
                continue;
            }
            if (vanish != null && vanish.isVanished(target) && !vanish.canSee(viewer)) {
                nextHidden.add(target.getUniqueId());
                continue;
            }
            if (shouldReveal(viewer, target, revealDistanceSq, closeDistance, requireLineOfSight)) {
                continue;
            }
            nextHidden.add(target.getUniqueId());
        }

        for (UUID targetId : currentlyHidden) {
            if (!nextHidden.contains(targetId)) {
                Player target = Bukkit.getPlayer(targetId);
                if (target != null && target.isOnline()) {
                    viewer.showPlayer(plugin, target);
                }
            }
        }
        for (UUID targetId : nextHidden) {
            if (!currentlyHidden.contains(targetId)) {
                Player target = Bukkit.getPlayer(targetId);
                if (target != null && target.isOnline()) {
                    viewer.hidePlayer(plugin, target);
                }
            }
        }

        if (nextHidden.isEmpty()) {
            hiddenFromViewer.remove(viewer.getUniqueId());
        } else {
            hiddenFromViewer.put(viewer.getUniqueId(), nextHidden);
        }
    }

    private boolean shouldReveal(Player viewer, Player target, double revealDistanceSq,
                                 double closeDistance, boolean requireLineOfSight) {
        if (viewer.getLocation().distanceSquared(target.getLocation()) > revealDistanceSq) {
            return false;
        }
        if (viewer.getLocation().distance(target.getLocation()) <= closeDistance) {
            return true;
        }
        if (!requireLineOfSight) {
            return true;
        }
        try {
            return viewer.hasLineOfSight(target);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private boolean shouldBypass(Player viewer) {
        if (SecurityUtil.bypasses(plugin, viewer)) {
            return true;
        }
        GameMode mode = viewer.getGameMode();
        return mode == GameMode.SPECTATOR;
    }

    public void revealAll(Player viewer) {
        if (viewer == null) {
            return;
        }
        Set<UUID> hidden = hiddenFromViewer.remove(viewer.getUniqueId());
        lastRefreshMs.remove(viewer.getUniqueId());
        if (hidden == null || hidden.isEmpty()) {
            return;
        }
        for (UUID targetId : hidden) {
            Player target = Bukkit.getPlayer(targetId);
            if (target != null && target.isOnline()) {
                viewer.showPlayer(plugin, target);
            }
        }
    }

    public void onQuit(Player player) {
        revealAll(player);
        hiddenFromViewer.remove(player.getUniqueId());
        lastRefreshMs.remove(player.getUniqueId());
        for (Set<UUID> hidden : hiddenFromViewer.values()) {
            hidden.remove(player.getUniqueId());
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(player)) {
                viewer.showPlayer(plugin, player);
            }
        }
    }

    public void onJoin(Player joined) {
        if (!enabled()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!joined.isOnline()) {
                return;
            }
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.equals(joined)) {
                    refreshViewer(viewer, false);
                }
            }
            refreshViewer(joined, false);
        }, 5L);
    }
}
