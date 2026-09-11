package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends players to the AFK zone after they have not moved for a configured duration.
 */
public final class AfkIdleService {

    private final RarUtils plugin;
    private final Map<UUID, Long> lastActivityMillis = new ConcurrentHashMap<>();
    private BukkitTask checkTask;

    public AfkIdleService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        if (!plugin.getShardshopConfig().getBoolean("idle-teleport.enabled", true)) {
            return;
        }
        int intervalSeconds = Math.max(15, plugin.getShardshopConfig().getInt("idle-teleport.check-interval-seconds", 30));
        checkTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkAll, 20L * intervalSeconds, 20L * intervalSeconds);
        for (Player player : Bukkit.getOnlinePlayers()) {
            recordActivity(player);
        }
    }

    public void stop() {
        if (checkTask != null) {
            checkTask.cancel();
            checkTask = null;
        }
        lastActivityMillis.clear();
    }

    public void recordActivity(Player player) {
        if (player == null) {
            return;
        }
        lastActivityMillis.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public void clear(Player player) {
        if (player != null) {
            lastActivityMillis.remove(player.getUniqueId());
        }
    }

    private void checkAll() {
        if (!plugin.getShardshopConfig().getBoolean("idle-teleport.enabled", true)) {
            return;
        }
        AfkTeleportService teleport = plugin.getAfkTeleportService();
        if (teleport == null) {
            return;
        }
        long idleMillis = idleMillis();
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!shouldCheck(player, teleport)) {
                continue;
            }
            long last = lastActivityMillis.getOrDefault(player.getUniqueId(), now);
            if (now - last >= idleMillis) {
                sendToAfk(player, teleport);
            }
        }
    }

    private void sendToAfk(Player player, AfkTeleportService teleport) {
        recordActivity(player);
        teleport.teleportIdle(player);
    }

    private boolean shouldCheck(Player player, AfkTeleportService teleport) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        FileConfiguration config = plugin.getShardshopConfig();
        String bypass = config.getString("idle-teleport.bypass-permission", "rarutils.afk.idle.bypass");
        if (bypass != null && !bypass.isBlank() && player.hasPermission(bypass)) {
            return false;
        }
        if (teleport.isInAfkZone(player)) {
            return false;
        }
        if (teleport.isTeleporting(player)) {
            return false;
        }
        if (plugin.getTeleportLockService() != null && plugin.getTeleportLockService().isTeleporting(player)) {
            return false;
        }
        if (plugin.getCombatService() != null && plugin.getCombatService().isInCombat(player)) {
            return false;
        }
        return teleport.hasEnabledPoints() || plugin.getAfkZoneService().worldTeleportLocation() != null;
    }

    private long idleMillis() {
        int minutes = Math.max(1, plugin.getShardshopConfig().getInt("idle-teleport.idle-minutes", 20));
        return minutes * 60_000L;
    }
}
