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

public final class AfkZoneService {

    private final RarUtils plugin;
    private final WorldGuardAfkHook worldGuardHook;
    private final Map<UUID, Boolean> cached = new ConcurrentHashMap<>();

    public AfkZoneService(RarUtils plugin, WorldGuardAfkHook worldGuardHook) {
        this.plugin = plugin;
        this.worldGuardHook = worldGuardHook;
    }

    public boolean isInAfkZone(Player player) {
        return isInAfkZone(player.getLocation(), player);
    }

    public boolean isInAfkZone(Location location, Player player) {
        String mode = zoneMode();
        boolean worldMatch = false;
        boolean regionMatch = false;

        if (mode.equals("world") || mode.equals("both")) {
            worldMatch = isInConfiguredAfkWorld(location);
        }
        if (mode.equals("worldguard") || mode.equals("both")) {
            regionMatch = player != null && worldGuardHook.isInAfkRegion(player);
        }

        return switch (mode) {
            case "world" -> worldMatch;
            case "worldguard" -> regionMatch;
            default -> worldMatch || regionMatch;
        };
    }

    public boolean isInConfiguredAfkWorld(Location location) {
        if (location.getWorld() == null) {
            return false;
        }
        String afkWorld = plugin.getShardshopConfig().getString("afk-world", "");
        return afkWorld != null && !afkWorld.isBlank()
                && location.getWorld().getName().equalsIgnoreCase(afkWorld);
    }

    public String configuredAfkWorld() {
        String afkWorld = plugin.getShardshopConfig().getString("afk-world", "");
        return afkWorld == null || afkWorld.isBlank() ? null : afkWorld;
    }

    public boolean hasAfkWorldConfigured() {
        return configuredAfkWorld() != null;
    }

    public void refresh(Player player) {
        boolean now = isInAfkZone(player);
        Boolean previous = cached.put(player.getUniqueId(), now);
        if (previous != null && previous == now) {
            return;
        }
        if (Boolean.TRUE.equals(now)) {
            plugin.getAfkRewardService().onEnterAfkZone(player);
        } else if (previous != null) {
            plugin.getAfkRewardService().onLeaveAfkZone(player);
        }
    }

    public void clear(Player player) {
        cached.remove(player.getUniqueId());
    }

    public boolean wasInZone(Player player) {
        return Boolean.TRUE.equals(cached.get(player.getUniqueId()));
    }

    public Location worldTeleportLocation() {
        if (!hasAfkWorldConfigured()) {
            return null;
        }
        AfkPoint worldPoint = AfkPoint.fromConfig(plugin.getShardshopConfig(), "world");
        if (worldPoint != null && worldPoint.enabled()) {
            return worldPoint.location();
        }
        FileConfiguration config = plugin.getShardshopConfig();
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

    public int totalArenaPlayers() {
        int count = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isInAfkZone(player)) {
                count++;
            }
        }
        return count;
    }

    private String zoneMode() {
        FileConfiguration config = plugin.getShardshopConfig();
        String mode = config.getString("afk-zone.mode", "both");
        if (mode == null) {
            return "both";
        }
        return mode.toLowerCase(Locale.ROOT);
    }
}
