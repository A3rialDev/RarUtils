package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AfkRewardService implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, Integer> secondsUntilShard = new ConcurrentHashMap<>();
    private BukkitTask tickTask;

    private volatile int intervalSeconds = 60;
    private volatile String actionbarTemplate = "&#b347ff&l⭐ &#FFFFFFNext shard: &#b347ff{seconds}";

    public AfkRewardService(RarUtils plugin) {
        this.plugin = plugin;
        reloadCache();
    }

    public void reloadCache() {
        FileConfiguration config = plugin.getShardshopConfig();
        intervalSeconds = Math.max(1, config.getInt("rewards.interval-seconds", 60));
        actionbarTemplate = config.getString("rewards.countdown-actionbar",
                "&#b347ff&l⭐ &#FFFFFFNext shard: &#b347ff{seconds}");
    }

    public void start() {
        if (tickTask != null) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        secondsUntilShard.clear();
    }

    public int getSecondsUntilShard(Player player) {
        return secondsUntilShard.getOrDefault(player.getUniqueId(), intervalSeconds);
    }

    public void onEnterAfkZone(Player player) {
        secondsUntilShard.put(player.getUniqueId(), intervalSeconds);
        updateActionbar(player, intervalSeconds);
    }

    public void onLeaveAfkZone(Player player) {
        secondsUntilShard.remove(player.getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            plugin.getAfkZoneService().refresh(player);
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        secondsUntilShard.remove(event.getPlayer().getUniqueId());
        plugin.getAfkZoneService().clear(event.getPlayer());
    }

    private void tick() {
        if (secondsUntilShard.isEmpty()) {
            return;
        }
        for (UUID uuid : secondsUntilShard.keySet().toArray(UUID[]::new)) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                secondsUntilShard.remove(uuid);
                continue;
            }
            if (!plugin.getAfkZoneService().wasInZone(player)) {
                secondsUntilShard.remove(uuid);
                continue;
            }
            if (plugin.getAfkTeleportService().isTeleporting(player)) {
                continue;
            }

            int remaining = secondsUntilShard.getOrDefault(uuid, intervalSeconds) - 1;
            if (remaining <= 0) {
                grantShard(player);
                remaining = intervalSeconds;
            }
            secondsUntilShard.put(uuid, remaining);
            updateActionbar(player, remaining);
        }
    }

    private void grantShard(Player player) {
        plugin.getShardBalanceService().addShards(player.getUniqueId(), 1L);
        FileConfiguration config = plugin.getShardshopConfig();
        MessageUtil.sendFeature(player, config, "shard-received");
        SoundUtil.play(player, config, "shard-received");
    }

    private void updateActionbar(Player player, int seconds) {
        String message = actionbarTemplate.replace("{seconds}", String.valueOf(Math.max(0, seconds)));
        player.sendActionBar(TextUtil.parse(message));
    }
}
