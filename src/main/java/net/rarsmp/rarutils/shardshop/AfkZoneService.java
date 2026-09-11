package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class AfkZoneService {

    private final RarUtils plugin;
    private final WorldGuardAfkHook worldGuardHook;
    private final Map<UUID, Boolean> cached = new ConcurrentHashMap<>();
    private final AtomicInteger arenaPlayerCount = new AtomicInteger();

    private volatile String cachedZoneMode = "both";
    private volatile String cachedAfkWorld = "";
    private volatile boolean worldOnlyMode;
    private volatile Location cachedWorldTeleportLocation;

    public AfkZoneService(RarUtils plugin, WorldGuardAfkHook worldGuardHook) {
        this.plugin = plugin;
        this.worldGuardHook = worldGuardHook;
        reloadCache();
    }

    public void reloadCache() {
        FileConfiguration config = plugin.getShardshopConfig();
        String mode = config.getString("afk-zone.mode", "both");
        cachedZoneMode = mode == null ? "both" : mode.toLowerCase(Locale.ROOT);
        worldOnlyMode = "world".equals(cachedZoneMode);

        String afkWorld = config.getString("afk-world", "");
        cachedAfkWorld = afkWorld == null ? "" : afkWorld;
        cachedWorldTeleportLocation = resolveWorldTeleportLocation(config);
        worldGuardHook.reloadCache();

        arenaPlayerCount.set(0);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isInAfkZone(player)) {
                cached.put(player.getUniqueId(), true);
                arenaPlayerCount.incrementAndGet();
            } else {
                cached.put(player.getUniqueId(), false);
            }
        }
    }

    public boolean isInAfkZone(Player player) {
        return isInAfkZone(player.getLocation(), player);
    }

    public boolean isInAfkZone(Location location, Player player) {
        String mode = cachedZoneMode;
        boolean worldMatch = false;
        boolean regionMatch = false;

        if (mode.equals("world") || mode.equals("both")) {
            worldMatch = isInConfiguredAfkWorld(location);
        }
        if (mode.equals("worldguard") || mode.equals("both")) {
            regionMatch = player != null && worldGuardHook.isInAfkRegion(player);
        }
        if (plugin.getGuardService() != null
                && plugin.getGuardService().zoneAt(location, net.rarsmp.rarutils.guard.GuardZoneType.AFK) != null) {
            regionMatch = true;
        }

        return switch (mode) {
            case "world" -> worldMatch || (plugin.getGuardService() != null
                    && plugin.getGuardService().zoneAt(location, net.rarsmp.rarutils.guard.GuardZoneType.AFK) != null);
            case "worldguard" -> regionMatch;
            default -> worldMatch || regionMatch;
        };
    }

    public boolean isInConfiguredAfkWorld(Location location) {
        if (location.getWorld() == null || cachedAfkWorld.isBlank()) {
            return false;
        }
        return location.getWorld().getName().equalsIgnoreCase(cachedAfkWorld);
    }

    public String configuredAfkWorld() {
        return cachedAfkWorld.isBlank() ? null : cachedAfkWorld;
    }

    public boolean hasAfkWorldConfigured() {
        return !cachedAfkWorld.isBlank();
    }

    public boolean shouldRecheckOnMove(Location from, Location to) {
        if (from.getWorld() != to.getWorld()) {
            return true;
        }
        if (worldOnlyMode && !worldGuardHook.isActive() && plugin.getGuardService() == null) {
            return false;
        }
        return from.getChunk().getX() != to.getChunk().getX()
                || from.getChunk().getZ() != to.getChunk().getZ();
    }

    public void refresh(Player player) {
        boolean now = isInAfkZone(player);
        Boolean previous = cached.put(player.getUniqueId(), now);
        if (previous != null && previous == now) {
            return;
        }
        if (Boolean.TRUE.equals(now) && !Boolean.TRUE.equals(previous)) {
            arenaPlayerCount.incrementAndGet();
            plugin.getAfkRewardService().onEnterAfkZone(player);
        } else if (Boolean.TRUE.equals(previous) && !Boolean.TRUE.equals(now)) {
            arenaPlayerCount.decrementAndGet();
            plugin.getAfkRewardService().onLeaveAfkZone(player);
        }
    }

    public void clear(Player player) {
        if (Boolean.TRUE.equals(cached.remove(player.getUniqueId()))) {
            arenaPlayerCount.decrementAndGet();
        }
    }

    public boolean wasInZone(Player player) {
        return Boolean.TRUE.equals(cached.get(player.getUniqueId()));
    }

    public Location worldTeleportLocation() {
        Location cached = cachedWorldTeleportLocation;
        return cached == null ? null : cached.clone();
    }

    public int totalArenaPlayers() {
        return Math.max(0, arenaPlayerCount.get());
    }

    private Location resolveWorldTeleportLocation(FileConfiguration config) {
        if (cachedAfkWorld.isBlank()) {
            return null;
        }
        AfkPoint worldPoint = AfkPoint.fromConfig(config, "world");
        if (worldPoint != null && worldPoint.enabled()) {
            return worldPoint.location();
        }
        ConfigurationSection points = config.getConfigurationSection("points");
        if (points == null) {
            return null;
        }
        for (String id : points.getKeys(false)) {
            AfkPoint point = AfkPoint.fromConfig(config, id);
            if (point != null && point.enabled() && point.worldArena()) {
                return point.location();
            }
        }
        return null;
    }
}
