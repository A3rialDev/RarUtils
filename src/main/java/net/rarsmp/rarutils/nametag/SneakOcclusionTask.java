package net.rarsmp.rarutils.nametag;

import net.rarsmp.rarutils.nametag.entity.NameTagEntity;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/**
 * Hides nametags from viewers without line-of-sight while the target is sneaking,
 * matching vanilla name-tag occlusion behind blocks.
 */
public final class SneakOcclusionTask {

    private final NameTagService service;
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
    }

    private void tick() {
        for (Player target : Bukkit.getOnlinePlayers()) {
            NameTagEntity tag = service.getEntityManager().getNameTagEntity(target);
            if (tag == null) {
                continue;
            }

            if (!target.isSneaking()) {
                for (Player viewer : Bukkit.getOnlinePlayers()) {
                    if (viewer.equals(target)) {
                        continue;
                    }
                    tag.getPassenger().addViewer(viewer.getUniqueId());
                }
                continue;
            }

            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (viewer.equals(target)) {
                    continue;
                }
                UUID viewerId = viewer.getUniqueId();
                if (viewer.getWorld().equals(target.getWorld()) && viewer.hasLineOfSight(target)) {
                    tag.getPassenger().addViewer(viewerId);
                } else {
                    tag.getPassenger().removeViewer(viewerId);
                }
            }
        }
    }
}
