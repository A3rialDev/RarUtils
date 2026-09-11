package net.rarsmp.rarutils.nametag;

import net.rarsmp.rarutils.nametag.entity.NameTagEntity;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hides nametags from viewers without line-of-sight while the target is sneaking,
 * matching vanilla name-tag occlusion behind blocks.
 */
public final class SneakOcclusionTask {

    private final NameTagService service;
    private final Map<UUID, Set<UUID>> hiddenFromViewers = new ConcurrentHashMap<>();
    private BukkitTask task;

    public SneakOcclusionTask(NameTagService service) {
        this.service = service;
    }

    public void start() {
        if (!service.getConfig().getBoolean("sneak.occlusion-enabled", true)) {
            return;
        }
        long interval = Math.max(1L, service.getConfig().getLong("sneak.occlusion-interval-ticks", 2L));
        task = Bukkit.getScheduler().runTaskTimer(service.getPlugin(), this::tick, interval, interval);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        hiddenFromViewers.clear();
    }

    public void handleQuit(UUID playerId) {
        hiddenFromViewers.remove(playerId);
        for (Set<UUID> viewers : hiddenFromViewers.values()) {
            viewers.remove(playerId);
        }
    }

    public void restoreTarget(Player target) {
        NameTagEntity tag = service.getEntityManager().getNameTagEntity(target);
        if (tag == null || tag.isPassengerHidden()) {
            hiddenFromViewers.remove(target.getUniqueId());
            return;
        }

        Set<UUID> hidden = hiddenFromViewers.remove(target.getUniqueId());
        if (hidden == null || hidden.isEmpty()) {
            return;
        }

        for (UUID viewerId : hidden) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                restoreViewer(tag, viewer);
            }
        }
    }

    private void tick() {
        for (Player target : Bukkit.getOnlinePlayers()) {
            updateTarget(target);
        }
    }

    public void updateTarget(Player target) {
        if (!service.getConfig().getBoolean("sneak.occlusion-enabled", true)) {
            return;
        }

        NameTagEntity tag = service.getEntityManager().getNameTagEntity(target);
        if (tag == null || tag.isPassengerHidden()) {
            return;
        }

        UUID targetId = target.getUniqueId();

        if (!target.isSneaking()) {
            Set<UUID> hidden = hiddenFromViewers.remove(targetId);
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (viewer.equals(target)) {
                    continue;
                }
                UUID viewerId = viewer.getUniqueId();
                if (hidden != null && hidden.contains(viewerId)) {
                    restoreViewer(tag, viewer);
                } else {
                    tag.getPassenger().addViewer(viewerId);
                }
            }
            return;
        }

        Set<UUID> hidden = hiddenFromViewers.computeIfAbsent(targetId, ignored -> ConcurrentHashMap.newKeySet());

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(target)) {
                continue;
            }
            UUID viewerId = viewer.getUniqueId();
            boolean visible = viewer.getWorld().equals(target.getWorld()) && viewer.hasLineOfSight(target);
            if (visible) {
                if (hidden.remove(viewerId)) {
                    restoreViewer(tag, viewer);
                } else {
                    tag.getPassenger().addViewer(viewerId);
                }
            } else if (hidden.add(viewerId)) {
                tag.getPassenger().removeViewer(viewerId);
            }
        }
    }

    private void restoreViewer(NameTagEntity tag, Player viewer) {
        tag.updateLocation();
        tag.getPassenger().removeViewer(viewer.getUniqueId());
        tag.getPassenger().addViewer(viewer.getUniqueId());
        tag.sendPassengerPacket(viewer);
    }
}
