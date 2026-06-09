package net.rarsmp.rarutils.crate;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;

public final class ScheduledKeyAllService {

    private final RarUtils plugin;

    private boolean enabled;
    private long intervalMillis;
    private String crateId;
    private int amount;
    private long nextRunAtMillis;
    private int taskId = -1;

    public ScheduledKeyAllService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        reload();
    }

    public void reload() {
        cancelTask();
        loadSettings();

        if (!enabled) {
            nextRunAtMillis = 0L;
            return;
        }

        if (nextRunAtMillis <= System.currentTimeMillis()) {
            nextRunAtMillis = System.currentTimeMillis() + intervalMillis;
        }
        scheduleNext();
    }

    public void shutdown() {
        cancelTask();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public long getSecondsUntilNext() {
        if (!enabled) {
            return -1L;
        }
        long millis = nextRunAtMillis - System.currentTimeMillis();
        if (millis <= 0L) {
            return 0L;
        }
        return (millis + 999L) / 1000L;
    }

    public String getFormattedCountdown() {
        if (!enabled) {
            return "";
        }
        long totalSeconds = getSecondsUntilNext();
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        if (minutes > 0L) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }

    private void loadSettings() {
        FileConfiguration config = plugin.getCrateSystem().getConfig();
        enabled = config.getBoolean("scheduled-keyall.enabled", false);
        int intervalMinutes = Math.max(1, config.getInt("scheduled-keyall.interval-minutes", 60));
        intervalMillis = intervalMinutes * 60_000L;
        crateId = config.getString("scheduled-keyall.crate", "");
        amount = Math.max(1, config.getInt("scheduled-keyall.amount", 1));
    }

    private void scheduleNext() {
        if (!enabled) {
            return;
        }
        long delayMillis = Math.max(1L, nextRunAtMillis - System.currentTimeMillis());
        long delayTicks = Math.max(1L, (delayMillis + 49L) / 50L);
        taskId = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            runKeyAll();
            nextRunAtMillis = System.currentTimeMillis() + intervalMillis;
            scheduleNext();
        }, delayTicks).getTaskId();
    }

    private void runKeyAll() {
        CrateSystem crates = plugin.getCrateSystem();
        if (crates == null || crateId == null || crateId.isBlank()) {
            plugin.getLogger().warning("Scheduled keyall skipped: no crate configured.");
            return;
        }
        if (!crates.hasCrate(crateId)) {
            plugin.getLogger().warning("Scheduled keyall skipped: crate '" + crateId + "' was not found.");
            return;
        }
        int granted = crates.grantKeyAllToAllOnline(crateId, amount, "SCHEDULED_KEYALL", "SYSTEM");
        plugin.getLogger().info("Scheduled keyall gave " + amount + " key(s) for crate '" + crateId + "' to "
                + granted + " online player(s).");
    }

    private void cancelTask() {
        if (taskId != -1) {
            Bukkit.getScheduler().cancelTask(taskId);
            taskId = -1;
        }
    }
}
