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
            return "Off";
        }
        long totalSeconds = getSecondsUntilNext();
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0L) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }

    private void loadSettings() {
        FileConfiguration config = plugin.getCrateSystem().getConfig();
        enabled = config.getBoolean("scheduled-keyall.enabled", false);
        int intervalHours = config.getInt("scheduled-keyall.interval-hours", -1);
        if (intervalHours > 0) {
            intervalMillis = intervalHours * 3_600_000L;
        } else {
            int intervalMinutes = Math.max(1, config.getInt("scheduled-keyall.interval-minutes", 60));
            intervalMillis = intervalMinutes * 60_000L;
        }
        String configuredCrate = config.getString("keyall.crate", "");
        if (configuredCrate == null || configuredCrate.isBlank()) {
            configuredCrate = config.getString("scheduled-keyall.crate", "");
        }
        crateId = configuredCrate == null ? "" : configuredCrate;
        int configuredAmount = config.getInt("keyall.amount", -1);
        if (configuredAmount <= 0) {
            configuredAmount = config.getInt("scheduled-keyall.amount", 1);
        }
        amount = Math.max(1, configuredAmount);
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
        if (crates == null || !crates.canRunScheduledKeyall()) {
            plugin.getLogger().warning("Scheduled keyall cancelled: no keyall crate configured.");
            return;
        }
        String crateId = crates.configuredKeyAllCrateId();
        int granted = crates.grantKeyAllToAllOnline(crateId, amount, "SCHEDULED_KEYALL", "SYSTEM");
        crates.recordScheduledKeyallDay();
        plugin.getLogger().info("Scheduled keyall gave " + amount + " key(s) for crate '" + crateId + "' to "
                + granted + " online player(s). Offline players can claim 1 key if they join today.");
    }

    private void cancelTask() {
        if (taskId != -1) {
            Bukkit.getScheduler().cancelTask(taskId);
            taskId = -1;
        }
    }
}
