package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DevModeService {

    private final RarUtils plugin;
    private final Set<UUID> enabled = ConcurrentHashMap.newKeySet();
    private BukkitTask updateTask;

    public DevModeService(RarUtils plugin) {
        this.plugin = plugin;
        startUpdateTask();
    }

    public void reload() {
        restartUpdateTask();
        for (UUID uuid : enabled) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                updateOverlay(player);
            }
        }
    }

    public void shutdown() {
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        enabled.clear();
    }

    public boolean isEnabled(Player player) {
        return enabled.contains(player.getUniqueId());
    }

    public boolean toggle(Player player) {
        if (isEnabled(player)) {
            disable(player);
            return false;
        }
        enable(player);
        return true;
    }

    public void enable(Player player) {
        enabled.add(player.getUniqueId());
        updateOverlay(player);
    }

    public void disable(Player player) {
        enabled.remove(player.getUniqueId());
        if (player.isOnline()) {
            player.sendActionBar(net.kyori.adventure.text.Component.empty());
        }
    }

    public void remove(Player player) {
        enabled.remove(player.getUniqueId());
    }

    private void startUpdateTask() {
        long interval = plugin.getDevModeConfig().getLong("display.interval-ticks", 20L);
        updateTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickOverlays, interval, interval);
    }

    private void restartUpdateTask() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        startUpdateTask();
    }

    private void tickOverlays() {
        if (enabled.isEmpty()) {
            return;
        }
        for (UUID uuid : enabled) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                enabled.remove(uuid);
                continue;
            }
            updateOverlay(player);
        }
    }

    private void updateOverlay(Player player) {
        FileConfiguration config = plugin.getDevModeConfig();
        String format = config.getString("display.format",
                "&#a855f7TPS &f{tps} &#888888▶ &#a855f7PLAYERS &f{players}&7/&f{max_players} &#888888▶ &#a855f7RAM &f{ram_used}&7MB&7/&f{ram_max}&7MB &#888888▶ &#a855f7ENTITIES &f{entities} &#888888▶ &#a855f7WORLD &f{world} &#888888▶ &#a855f7PING &f{ping}&7ms &#888888▶ &#a855f7MODE &f{gamemode}");

        RamStats ram = readRamStats();
        String line = format
                .replace("{tps}", formatTps())
                .replace("{players}", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("{max_players}", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("{ram_used}", ram.usedMb())
                .replace("{ram_max}", ram.maxMb())
                .replace("{ram}", ram.usedMb() + "/" + ram.maxMb())
                .replace("{entities}", String.valueOf(entityCount(player.getWorld())))
                .replace("{world}", player.getWorld().getName())
                .replace("{ping}", String.valueOf(player.getPing()))
                .replace("{gamemode}", formatGamemode(player));

        player.sendActionBar(TextUtil.parse(line));
    }

    private String formatTps() {
        double[] tps = Bukkit.getServer().getTPS();
        double value = tps.length > 0 ? tps[0] : 20.0;
        return String.format(Locale.US, "%.2f", Math.max(0.0, value));
    }

    private RamStats readRamStats() {
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long usedBytes = heap.getUsed();
        long maxBytes = heap.getMax();
        if (maxBytes <= 0) {
            maxBytes = heap.getCommitted();
        }
        if (maxBytes <= 0) {
            maxBytes = Runtime.getRuntime().maxMemory();
        }
        double usedMb = usedBytes / (1024.0 * 1024.0);
        double maxMb = maxBytes / (1024.0 * 1024.0);
        return new RamStats(
                String.format(Locale.US, "%.0f", usedMb),
                String.format(Locale.US, "%.0f", maxMb)
        );
    }

    private record RamStats(String usedMb, String maxMb) {
    }

    private int entityCount(World world) {
        return world.getEntities().size();
    }

    private String formatGamemode(Player player) {
        String name = player.getGameMode().name().toLowerCase(Locale.ROOT);
        if (name.isEmpty()) {
            return name;
        }
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
