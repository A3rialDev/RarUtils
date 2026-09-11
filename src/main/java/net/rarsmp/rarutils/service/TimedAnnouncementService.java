package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.scheduler.BukkitTask;

public final class TimedAnnouncementService {

    private final RarUtils plugin;
    private BukkitTask task;
    private int step;

    public TimedAnnouncementService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        FileConfiguration config = plugin.getAnnouncementsConfig();
        if (!config.getBoolean("enabled", true)) {
            return;
        }
        long periodTicks = resolvePeriodTicks(config);
        long initialTicks = resolveInitialDelayTicks(config, periodTicks);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::broadcastNext, initialTicks, periodTicks);
    }

    private static long resolveInitialDelayTicks(FileConfiguration config, long periodTicks) {
        int minutes = config.getInt("initial-delay-minutes", -1);
        if (minutes > 0) {
            return minutes * 60L * 20L;
        }
        return periodTicks;
    }

    private static long resolvePeriodTicks(FileConfiguration config) {
        int minutes = config.getInt("interval-minutes", -1);
        if (minutes > 0) {
            return minutes * 60L * 20L;
        }
        int hours = Math.max(1, config.getInt("interval-hours", 4));
        return hours * 60L * 60L * 20L;
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void broadcastNext() {
        FileConfiguration config = plugin.getAnnouncementsConfig();
        if (!config.getBoolean("enabled", true)) {
            return;
        }
        String type = step % 2 == 0 ? "discord" : "store";
        step++;
        if ("discord".equals(type) && !plugin.getFeatureManager().isEnabled("discord")) {
            type = "store";
        } else if ("store".equals(type) && !plugin.getFeatureManager().isEnabled("store")) {
            type = "discord";
        }
        plugin.getLinkService().broadcastLink(type);
    }
}
