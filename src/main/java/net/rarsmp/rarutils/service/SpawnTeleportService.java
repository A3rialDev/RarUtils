package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.spawn.SpawnPoint;
import net.rarsmp.rarutils.util.DevSettingsUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnTeleportService {

    private static final double NEARBY_RADIUS = 64.0;

    private final RarUtils plugin;
    private final Map<UUID, ActiveTeleport> activeTeleports = new HashMap<>();
    private final Set<UUID> recentSpawnArrivals = ConcurrentHashMap.newKeySet();

    private volatile List<String> cachedPointIds = List.of();
    private volatile Map<String, SpawnPoint> cachedPoints = Map.of();
    private volatile Location cachedDefaultSpawn;
    private volatile int cachedCountdownSeconds = 5;

    public SpawnTeleportService(RarUtils plugin) {
        this.plugin = plugin;
        rebuildCache();
    }

    public void rebuildCache() {
        FileConfiguration config = plugin.getSpawnConfig();
        Map<String, SpawnPoint> points = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("points");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                SpawnPoint point = SpawnPoint.fromConfig(config, id);
                if (point != null) {
                    points.put(id, point);
                }
            }
        }

        List<String> ids;
        if (!points.isEmpty()) {
            ids = List.copyOf(points.keySet());
        } else {
            ids = List.copyOf(config.getStringList("gui.pages"));
        }

        Location defaultSpawn = resolveDefaultSpawn(config, ids, points);
        cachedPointIds = ids;
        cachedPoints = Map.copyOf(points);
        cachedDefaultSpawn = defaultSpawn;
        cachedCountdownSeconds = Math.max(1, config.getInt("teleport.countdown", 5));
    }

    private static Location resolveDefaultSpawn(FileConfiguration config, List<String> ids, Map<String, SpawnPoint> points) {
        String defaultId = config.getString("default-spawn", "1");
        SpawnPoint point = findPoint(defaultId, points);
        if (point == null) {
            point = SpawnPoint.fromConfig(config, defaultId);
        }
        if (point != null && point.enabled()) {
            return point.location();
        }
        for (String id : ids) {
            SpawnPoint fallback = findPoint(id, points);
            if (fallback == null) {
                fallback = SpawnPoint.fromConfig(config, id);
            }
            if (fallback != null && fallback.enabled()) {
                return fallback.location();
            }
        }
        return Bukkit.getWorlds().getFirst().getSpawnLocation();
    }

    private static SpawnPoint findPoint(String pointId, Map<String, SpawnPoint> points) {
        if (pointId == null || pointId.isBlank()) {
            return null;
        }
        SpawnPoint point = points.get(pointId);
        if (point != null) {
            return point;
        }
        for (Map.Entry<String, SpawnPoint> entry : points.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(pointId)) {
                return entry.getValue();
            }
        }
        return null;
    }

    public List<String> getSpawnPointIds() {
        return cachedPointIds;
    }

    public SpawnPoint getPoint(String pointId) {
        return resolvePoint(pointId);
    }

    public boolean isValidPoint(String pointId) {
        SpawnPoint point = resolvePoint(pointId);
        return point != null && point.enabled();
    }

    public void teleportToDefault(Player player) {
        FileConfiguration config = plugin.getSpawnConfig();
        String defaultId = config.getString("default-spawn", "1");
        teleportToPoint(player, defaultId);
    }

    public boolean isRecentSpawnArrival(Player player) {
        return recentSpawnArrivals.contains(player.getUniqueId());
    }

    private SpawnPoint resolvePoint(String pointId) {
        if (pointId == null || pointId.isBlank()) {
            return null;
        }
        SpawnPoint cached = cachedPoints.get(pointId);
        if (cached != null) {
            return cached;
        }
        for (Map.Entry<String, SpawnPoint> entry : cachedPoints.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(pointId)) {
                return entry.getValue();
            }
        }
        return SpawnPoint.fromConfig(plugin.getSpawnConfig(), pointId);
    }

    public void teleportToPoint(Player player, String pointId) {
        FileConfiguration config = plugin.getSpawnConfig();
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "already-teleporting");
            SoundUtil.play(player, config, "already-teleporting");
            return;
        }
        if (plugin.getSpawnCooldownService().isOnCooldown(player)) {
            int remaining = plugin.getSpawnCooldownService().getRemainingSeconds(player);
            MessageUtil.sendFeature(player, config, "cooldown", "{seconds}", String.valueOf(remaining));
            return;
        }

        SpawnPoint point = resolvePoint(pointId);
        if (point == null || !point.enabled()) {
            MessageUtil.sendFeature(player, config, "spawn-not-found", "{spawn}", pointId);
            return;
        }
        if (point.isFull(NEARBY_RADIUS)) {
            MessageUtil.sendFeature(player, config, "spawn-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }
        beginTeleport(player, point.location());
    }

    public Location defaultSpawnLocation() {
        Location cached = cachedDefaultSpawn;
        return cached == null ? null : cached.clone();
    }

    public void teleportRandom(Player player) {
        FileConfiguration config = plugin.getSpawnConfig();
        List<String> available = new ArrayList<>();
        for (String id : cachedPointIds) {
            SpawnPoint point = resolvePoint(id);
            if (point != null && point.enabled() && !point.isFull(NEARBY_RADIUS)) {
                available.add(id);
            }
        }
        if (available.isEmpty()) {
            MessageUtil.sendFeature(player, config, "spawn-full");
            SoundUtil.play(player, config, "teleport-cancel");
            return;
        }
        String chosen = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        teleportToPoint(player, chosen);
    }

    public void cancelTeleport(Player player, boolean moved) {
        ActiveTeleport active = activeTeleports.remove(player.getUniqueId());
        if (active != null) {
            active.cancelTasks();
        }
        if (moved) {
            MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "cancel-moved");
            SoundUtil.play(player, plugin.getSpawnConfig(), "teleport-cancel");
        }
    }

    public boolean isTeleporting(Player player) {
        return activeTeleports.containsKey(player.getUniqueId());
    }

    public void handleMove(Player player, Location to) {
        ActiveTeleport active = activeTeleports.get(player.getUniqueId());
        if (active != null && active.hasMoved(to)) {
            cancelTeleport(player, true);
        }
    }

    private void beginTeleport(Player player, Location destination) {
        if (DevSettingsUtil.bypassesTeleportCountdown(plugin, player)) {
            player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                markSpawnArrival(player);
                plugin.getSpawnCooldownService().applyCooldown(player);
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "success");
                SoundUtil.play(player, plugin.getSpawnConfig(), "teleport-success");
            }));
            return;
        }
        Location startLoc = player.getLocation().clone();
        ActiveTeleport active = new ActiveTeleport(player.getUniqueId(), startLoc, cachedCountdownSeconds);
        activeTeleports.put(player.getUniqueId(), active);
        active.beginCountdown(() -> {
            if (!player.isOnline() || player.isDead()) {
                activeTeleports.remove(player.getUniqueId());
                return;
            }
            activeTeleports.remove(player.getUniqueId());
            player.teleportAsync(destination).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                markSpawnArrival(player);
                plugin.getSpawnCooldownService().applyCooldown(player);
                MessageUtil.sendFeature(player, plugin.getSpawnConfig(), "success");
                SoundUtil.play(player, plugin.getSpawnConfig(), "teleport-success");
            }));
        });
    }

    private void markSpawnArrival(Player player) {
        UUID uuid = player.getUniqueId();
        recentSpawnArrivals.add(uuid);
        Bukkit.getScheduler().runTaskLater(plugin, () -> recentSpawnArrivals.remove(uuid), 40L);
    }

    private final class ActiveTeleport {
        private final UUID playerId;
        private final Location startLocation;
        private int secondsLeft;
        private int taskId = -1;

        private ActiveTeleport(UUID playerId, Location startLocation, int secondsLeft) {
            this.playerId = playerId;
            this.startLocation = startLocation;
            this.secondsLeft = secondsLeft;
        }

        private void beginCountdown(Runnable completion) {
            taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
                Player player = Bukkit.getPlayer(playerId);
                if (player == null || !player.isOnline() || player.isDead()) {
                    cancelTasks();
                    activeTeleports.remove(playerId);
                    return;
                }
                if (secondsLeft <= 0) {
                    cancelTasks();
                    completion.run();
                    return;
                }
                FileConfiguration config = plugin.getSpawnConfig();
                MessageUtil.sendFeature(player, config, "countdown", "{seconds}", String.valueOf(secondsLeft));
                SoundUtil.playCountdownTick(player, config);
                secondsLeft--;
            }, 0L, 20L);
        }

        private void cancelTasks() {
            if (taskId != -1) {
                Bukkit.getScheduler().cancelTask(taskId);
                taskId = -1;
            }
        }

        private boolean hasMoved(Location to) {
            return TeleportMovement.hasHorizontalMoved(startLocation, to);
        }
    }
}
