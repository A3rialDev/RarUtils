package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUnloadChunk;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits which chunk packets each player receives so freecam clients cannot
 * retain or request terrain outside the chunk(s) the server thinks they occupy.
 */
public final class AntiFreecamService {

    private final RarUtils plugin;
    private final Map<UUID, Set<Long>> trackedChunks = new ConcurrentHashMap<>();

    public AntiFreecamService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public RarUtils getPlugin() {
        return plugin;
    }

    public boolean enabled() {
        return plugin.getSecurityConfig().getBoolean("anti-freecam.enabled", true);
    }

    /** Packet filtering + view clamp — opt-in only; advanced-mode uses block masking instead. */
    public boolean strictChunkLoadingEnabled() {
        return enabled()
                && plugin.getSecurityConfig().getBoolean("anti-freecam.strict-chunk-loading", false);
    }

    public boolean advancedModeEnabled() {
        return enabled()
                && plugin.getSecurityConfig().getBoolean("anti-freecam.advanced-mode", false);
    }

    public boolean chunkUnloadOnLeaveEnabled() {
        return strictChunkLoadingEnabled()
                && plugin.getSecurityConfig().getBoolean("anti-freecam.chunk-unload-on-leave", false);
    }

    /** Limits client render distance without cancelling chunk packets (safe for normal players). */
    public boolean viewClampEnabled() {
        return enabled()
                && plugin.getSecurityConfig().getBoolean("anti-freecam.clamp-view-distance", true);
    }

    /** Apply anti-freecam limits: view clamp always; packet filter only when strict mode is on. */
    public void applySecuritySettings(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (SecurityUtil.bypasses(plugin, player)) {
            resetPlayerSettings(player);
            return;
        }
        if (strictChunkLoadingEnabled()) {
            applyPlayerSettings(player);
            return;
        }
        if (viewClampEnabled()) {
            applyViewClamp(player);
        } else {
            resetPlayerSettings(player);
        }
    }

    public void applyViewClamp(Player player) {
        if (player == null || !player.isOnline() || !viewClampEnabled()) {
            return;
        }
        if (SecurityUtil.bypasses(plugin, player)) {
            resetPlayerSettings(player);
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        int serverView = Bukkit.getViewDistance();
        int serverSimulation = Bukkit.getServer().getSimulationDistance();
        int view;
        int simulation;
        if (advancedModeEnabled()) {
            view = Math.max(2, config.getInt("anti-freecam.advanced.view-distance", 8));
            simulation = Math.max(2, config.getInt("anti-freecam.advanced.simulation-distance", 8));
        } else {
            view = readDistance(config, "anti-freecam.view-distance", serverView);
            simulation = readDistance(config, "anti-freecam.simulation-distance", serverSimulation);
            if (view == serverView && config.getInt("anti-freecam.view-distance", -1) < 0) {
                view = Math.max(2, config.getInt("anti-freecam.chunk-load-radius", 6));
            }
        }
        view = Math.min(view, serverView);
        simulation = Math.min(simulation, serverSimulation);
        try {
            player.setViewDistance(view);
            player.setSendViewDistance(view);
            player.setSimulationDistance(simulation);
        } catch (Throwable ignored) {
        }
    }

    public void applyPlayerSettings(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!strictChunkLoadingEnabled()) {
            applyViewClamp(player);
            return;
        }
        if (SecurityUtil.bypasses(plugin, player)) {
            resetPlayerSettings(player);
            return;
        }
        FileConfiguration config = plugin.getSecurityConfig();
        int serverView = Bukkit.getViewDistance();
        int serverSimulation = Bukkit.getServer().getSimulationDistance();
        int view = readDistance(config, "anti-freecam.view-distance", serverView);
        int simulation = readDistance(config, "anti-freecam.simulation-distance", serverSimulation);
        if (advancedModeEnabled()) {
            int advancedView = Math.max(2, config.getInt("anti-freecam.advanced.view-distance", 6));
            int advancedSimulation = Math.max(2, config.getInt("anti-freecam.advanced.simulation-distance", 6));
            int packetRadius = Math.max(2, config.getInt("anti-freecam.advanced.chunk-radius", 4));
            view = Math.max(advancedView, packetRadius);
            simulation = Math.max(advancedSimulation, packetRadius);
        }
        view = Math.min(view, serverView);
        simulation = Math.min(simulation, serverSimulation);
        try {
            player.setViewDistance(view);
            player.setSendViewDistance(view);
            player.setSimulationDistance(simulation);
        } catch (Throwable ignored) {
        }
    }

    private static int readDistance(FileConfiguration config, String path, int serverDefault) {
        if (!config.contains(path) || config.getInt(path) < 0) {
            return serverDefault;
        }
        return Math.max(2, config.getInt(path));
    }

    public void resetPlayerSettings(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        int serverView = Bukkit.getViewDistance();
        int serverSimulation = Bukkit.getServer().getSimulationDistance();
        try {
            player.setViewDistance(serverView);
            player.setSendViewDistance(serverView);
            player.setSimulationDistance(serverSimulation);
        } catch (Throwable ignored) {
        }
    }

    public void ensureNormalRenderDistance(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (SecurityUtil.bypasses(plugin, player)) {
            resetPlayerSettings(player);
            return;
        }
        if (viewClampEnabled()) {
            applyViewClamp(player);
            return;
        }
        if (strictChunkLoadingEnabled()) {
            return;
        }
        int serverView = Bukkit.getViewDistance();
        int serverSimulation = Bukkit.getServer().getSimulationDistance();
        try {
            if (player.getViewDistance() < serverView || player.getSendViewDistance() < serverView) {
                resetPlayerSettings(player);
            }
        } catch (Throwable ignored) {
            resetPlayerSettings(player);
        }
        try {
            if (player.getSimulationDistance() < serverSimulation) {
                player.setSimulationDistance(serverSimulation);
            }
        } catch (Throwable ignored) {
        }
    }

    public void refreshAllOnline() {
        ObfuscationService obfuscation = plugin.getObfuscationService();
        for (Player player : Bukkit.getOnlinePlayers()) {
            applySecuritySettings(player);
            if (obfuscation != null && !SecurityUtil.bypassesObfuscation(plugin, player)) {
                obfuscation.refreshLoadedChunks(player);
            }
        }
    }

    public void resetAllOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            resetPlayerSettings(player);
        }
    }

    /**
     * @return true when the chunk packet should be sent to the player
     */
    public boolean shouldSendChunk(Player player, Chunk chunk) {
        if (chunk == null) {
            return false;
        }
        return shouldSendChunk(player, chunk.getX(), chunk.getZ());
    }

    public boolean shouldSendChunk(Player player, int chunkX, int chunkZ) {
        if (!strictChunkLoadingEnabled() || SecurityUtil.bypasses(plugin, player)) {
            return true;
        }
        Location location = player.getLocation();
        if (location.getWorld() == null) {
            return true;
        }
        int radius = effectiveChunkLoadRadius(player);
        Chunk playerChunk = location.getChunk();
        int dx = Math.abs(chunkX - playerChunk.getX());
        int dz = Math.abs(chunkZ - playerChunk.getZ());
        return Math.max(dx, dz) <= radius;
    }

    /** Radius used for packet filtering — advanced mode uses a fixed small radius. */
    public int packetChunkRadius(Player player) {
        FileConfiguration config = plugin.getSecurityConfig();
        if (advancedModeEnabled()) {
            return Math.max(2, config.getInt("anti-freecam.advanced.chunk-radius", 4));
        }
        int configured = chunkLoadRadius(config);
        if (configured >= 0) {
            return Math.max(2, configured);
        }
        return Math.max(2, Math.min(player.getViewDistance(), 6));
    }

    public void trackChunkSent(Player player, int chunkX, int chunkZ) {
        if (!chunkUnloadOnLeaveEnabled()) {
            return;
        }
        trackedChunks.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>())
                .add(packChunk(chunkX, chunkZ));
    }

    public void clearTrackedChunks(Player player) {
        trackedChunks.remove(player.getUniqueId());
    }

    /** Force the server to resend chunks around the player after op/deop transitions. */
    public void resyncChunksAround(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Location location = player.getLocation();
        if (location.getWorld() == null) {
            return;
        }
        Chunk center = location.getChunk();
        int radius = strictChunkLoadingEnabled()
                ? Math.min(effectiveChunkLoadRadius(player), 8)
                : Bukkit.getViewDistance();
        refreshChunkArea(location.getWorld(), center.getX(), center.getZ(), radius);
    }

    /** Reset client view distance and resend nearby terrain — only for recovery after strict-mode glitches. */
    public void repairChunkView(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        clearTrackedChunks(player);
        applySecuritySettings(player);
        if (strictChunkLoadingEnabled()) {
            Location location = player.getLocation();
            if (location.getWorld() != null) {
                Chunk center = location.getChunk();
                refreshChunkArea(location.getWorld(), center.getX(), center.getZ(),
                        Math.min(effectiveChunkLoadRadius(player), 6));
            }
        }
    }

    private void refreshChunkArea(org.bukkit.World world, int centerX, int centerZ, int radius) {
        int clamped = Math.max(2, Math.min(radius, 16));
        for (int dx = -clamped; dx <= clamped; dx++) {
            for (int dz = -clamped; dz <= clamped; dz++) {
                try {
                    world.refreshChunk(centerX + dx, centerZ + dz);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public void unloadDistantChunks(Player player) {
        if (!chunkUnloadOnLeaveEnabled() || SecurityUtil.bypasses(plugin, player)) {
            return;
        }
        if (Bukkit.getPluginManager().getPlugin("PacketEvents") == null) {
            return;
        }
        Set<Long> tracked = trackedChunks.get(player.getUniqueId());
        if (tracked == null || tracked.isEmpty()) {
            return;
        }
        Location location = player.getLocation();
        if (location.getWorld() == null) {
            return;
        }
        Chunk center = location.getChunk();
        int radius = effectiveChunkLoadRadius(player);
        Iterator<Long> iterator = tracked.iterator();
        while (iterator.hasNext()) {
            long packed = iterator.next();
            int chunkX = chunkXOf(packed);
            int chunkZ = chunkZOf(packed);
            int dx = Math.abs(chunkX - center.getX());
            int dz = Math.abs(chunkZ - center.getZ());
            if (Math.max(dx, dz) > radius) {
                sendUnloadChunk(player, chunkX, chunkZ);
                iterator.remove();
            }
        }
    }

    private void sendUnloadChunk(Player player, int chunkX, int chunkZ) {
        try {
            WrapperPlayServerUnloadChunk packet = new WrapperPlayServerUnloadChunk(chunkX, chunkZ);
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
        } catch (Throwable ignored) {
        }
    }

    private static long packChunk(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    private static int chunkXOf(long packed) {
        return (int) (packed >> 32);
    }

    private static int chunkZOf(long packed) {
        return (int) packed;
    }

    /** Never below the player's render distance — otherwise the client receives void. */
    public int effectiveChunkLoadRadius(Player player) {
        FileConfiguration config = plugin.getSecurityConfig();
        int configured = chunkLoadRadius(config);
        if (configured < 0) {
            return Math.max(2, player.getViewDistance());
        }
        int viewRadius = Math.max(2, player.getViewDistance());
        return Math.max(configured, viewRadius);
    }

    public int chunkLoadRadius() {
        return chunkLoadRadius(plugin.getSecurityConfig());
    }

    private static int chunkLoadRadius(FileConfiguration config) {
        if (config.contains("anti-freecam.chunk-load-radius")) {
            return config.getInt("anti-freecam.chunk-load-radius");
        }
        return config.getInt("anti-freecam.visit-radius", -1);
    }
}
