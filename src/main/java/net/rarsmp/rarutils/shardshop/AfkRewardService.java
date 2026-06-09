package net.rarsmp.rarutils.shardshop;

import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AfkRewardService implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, Integer> secondsUntilShard = new ConcurrentHashMap<>();
    private BukkitTask tickTask;

    public AfkRewardService(RarUtils plugin) {
        this.plugin = plugin;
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
        return secondsUntilShard.getOrDefault(player.getUniqueId(), intervalSeconds());
    }

    public void onEnterAfkZone(Player player) {
        showAfkTitle(player);
        secondsUntilShard.put(player.getUniqueId(), intervalSeconds());
        updateActionbar(player, intervalSeconds());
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
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!plugin.getAfkZoneService().isInAfkZone(player)) {
                secondsUntilShard.remove(player.getUniqueId());
                continue;
            }
            if (plugin.getAfkTeleportService().isTeleporting(player)) {
                continue;
            }

            int remaining = secondsUntilShard.getOrDefault(player.getUniqueId(), intervalSeconds());
            remaining--;
            if (remaining <= 0) {
                grantShard(player);
                remaining = intervalSeconds();
            }
            secondsUntilShard.put(player.getUniqueId(), remaining);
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
        FileConfiguration config = plugin.getShardshopConfig();
        String template = config.getString("rewards.countdown-actionbar", "&fNext shard: &#b347ff{seconds}s");
        String message = template.replace("{seconds}", String.valueOf(Math.max(0, seconds)));
        player.sendActionBar(TextUtil.parse(message));
    }

    private void showAfkTitle(Player player) {
        FileConfiguration config = plugin.getShardshopConfig();
        String title = config.getString("rewards.title", "&#b347ff&lAFK");
        String subtitle = config.getString("rewards.subtitle", "&fEarn shards afk");
        player.showTitle(Title.title(
                TextUtil.parse(title),
                TextUtil.parse(subtitle),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(3), Duration.ofMillis(500))
        ));
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.9f, 1.15f);
    }

    private int intervalSeconds() {
        return Math.max(1, plugin.getShardshopConfig().getInt("rewards.interval-seconds", 60));
    }
}
