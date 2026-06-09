package net.rarsmp.rarutils.crossserver;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.AsyncExecutor;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CrossServerService {

    private final RarUtils plugin;
    private final CrossServerRepository repository;
    private final Map<UUID, Long> transferCooldowns = new ConcurrentHashMap<>();
    private int heartbeatTaskId = -1;
    private String runtimeServerName;

    public CrossServerService(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.repository = new CrossServerRepository(plugin, asyncExecutor);
    }

    public void start() throws Exception {
        repository.connect();
        runtimeServerName = plugin.getDatabaseService().getServerName();
        heartbeatTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::heartbeat, 20L, 20L * 30L);
    }

    public void shutdown() {
        if (heartbeatTaskId != -1) {
            Bukkit.getScheduler().cancelTask(heartbeatTaskId);
            heartbeatTaskId = -1;
        }
        repository.close();
    }

    public CrossServerRepository getRepository() {
        return repository;
    }

    public boolean isBorderEnabled() {
        return plugin.getDatabaseService().getConfig().getBoolean("cross-server.border.enabled", false);
    }

    public boolean isCrossServerConfigured() {
        return plugin.getDatabaseService().isCrossServerEnabled()
                && currentServerName() != null
                && !currentServerName().isBlank()
                && repository.isConnected();
    }

    public String currentServerName() {
        if (runtimeServerName != null && !runtimeServerName.isBlank()) {
            return runtimeServerName.trim();
        }
        return plugin.getDatabaseService().getServerName();
    }

    public void setRuntimeServerName(String serverName) {
        this.runtimeServerName = serverName == null ? "" : serverName.trim();
        heartbeat();
    }

    public String resolveDisplayName(String serverId) {
        if (serverId == null || serverId.isBlank()) {
            return "Unknown";
        }
        ConfigurationSection servers = plugin.getDatabaseService().getConfig().getConfigurationSection("cross-server.servers");
        if (servers != null) {
            ConfigurationSection section = servers.getConfigurationSection(serverId);
            if (section != null) {
                String display = section.getString("display-name");
                if (display != null && !display.isBlank()) {
                    return display;
                }
            }
        }
        return plugin.getPlayerPresenceService() != null
                ? plugin.getPlayerPresenceService().resolveDisplayName(serverId)
                : serverId;
    }

    public BorderSettings borderSettings() {
        ConfigurationSection section = plugin.getDatabaseService().getConfig().getConfigurationSection("cross-server.border");
        if (section == null) {
            return BorderSettings.disabled();
        }
        return BorderSettings.from(section);
    }

    public Optional<BorderDirection> crossedDirection(Location location, BorderSettings border) {
        if (!border.enabled()) {
            return Optional.empty();
        }
        if (!border.worldName().equalsIgnoreCase(location.getWorld().getName())) {
            return Optional.empty();
        }
        double x = location.getX();
        double z = location.getZ();
        if (z > border.maxZ()) {
            return Optional.of(BorderDirection.NORTH);
        }
        if (z < border.minZ()) {
            return Optional.of(BorderDirection.SOUTH);
        }
        if (x > border.maxX()) {
            return Optional.of(BorderDirection.EAST);
        }
        if (x < border.minX()) {
            return Optional.of(BorderDirection.WEST);
        }
        return Optional.empty();
    }

    public Location clampInside(Location location, BorderSettings border) {
        double x = clamp(location.getX(), border.minX() + 1, border.maxX() - 1);
        double z = clamp(location.getZ(), border.minZ() + 1, border.maxZ() - 1);
        return new Location(location.getWorld(), x, location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    public Location borderEdgeLocation(BorderDirection direction, BorderSettings border) {
        World world = Bukkit.getWorld(border.worldName());
        if (world == null) {
            return null;
        }
        double x = (border.minX() + border.maxX()) / 2.0;
        double z = (border.minZ() + border.maxZ()) / 2.0;
        double y = world.getHighestBlockYAt((int) x, (int) z) + 1.0;
        return switch (direction) {
            case NORTH -> new Location(world, x, y, border.maxZ() - 2);
            case SOUTH -> new Location(world, x, y, border.minZ() + 2);
            case EAST -> new Location(world, border.maxX() - 2, y, z);
            case WEST -> new Location(world, border.minX() + 2, y, z);
        };
    }

    public void handleBorderCross(Player player, BorderDirection direction) {
        BorderSettings border = borderSettings();
        String targetServer = border.linkedServer(direction);
        if (targetServer == null || targetServer.isBlank()) {
            pushBack(player, border, "border-no-link");
            return;
        }
        if (!isCrossServerConfigured()) {
            pushBack(player, border, "border-blocked");
            return;
        }
        long now = System.currentTimeMillis();
        Long last = transferCooldowns.get(player.getUniqueId());
        if (last != null && now - last < 3000L) {
            return;
        }
        transferCooldowns.put(player.getUniqueId(), now);

        Location from = player.getLocation();
        CrossServerRepository.PendingTransfer pending = new CrossServerRepository.PendingTransfer(
                border.worldName(),
                from.getX(),
                from.getY(),
                from.getZ(),
                from.getYaw(),
                from.getPitch(),
                direction);
        repository.savePendingTransferSync(player.getUniqueId(), pending);

        MessageUtil.sendFeature(player, plugin.getCrossServerConfig(), "transferring",
                "{server}", resolveDisplayName(targetServer));
        connectPlayer(player, targetServer);
    }

    public void pushBack(Player player, BorderSettings border, String messageKey) {
        Location clamped = clampInside(player.getLocation(), border);
        player.teleport(clamped);
        MessageUtil.sendFeature(player, plugin.getCrossServerConfig(), messageKey);
    }

    public void connectPlayer(Player player, String server) {
        if (!Bukkit.getMessenger().isOutgoingChannelRegistered(plugin, "BungeeCord")) {
            player.sendMessage("Cross-server proxy channel is not registered.");
            return;
        }
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("Connect");
        out.writeUTF(server);
        player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray());
    }

    public Location resolveArrival(CrossServerRepository.PendingTransfer transfer, BorderSettings border) {
        World world = Bukkit.getWorld(border.worldName());
        if (world == null) {
            world = Bukkit.getWorlds().getFirst();
        }
        double padding = border.arrivalPadding();
        BorderDirection arrival = transfer.direction().opposite();
        double x = clamp(transfer.x(), border.minX() + padding, border.maxX() - padding);
        double z = clamp(transfer.z(), border.minZ() + padding, border.maxZ() - padding);
        switch (arrival) {
            case NORTH -> z = border.maxZ() - padding;
            case SOUTH -> z = border.minZ() + padding;
            case EAST -> x = border.maxX() - padding;
            case WEST -> x = border.minX() + padding;
        }
        double y = Math.max(transfer.y(), world.getHighestBlockYAt((int) x, (int) z) + 1.0);
        return new Location(world, x, y, z, transfer.yaw(), transfer.pitch());
    }

    public void notifyOpJoin(Player player) {
        if (!player.isOp() && !player.hasPermission("rarutils.crossserver.join-notify")) {
            return;
        }
        MessageUtil.sendFeature(player, plugin.getCrossServerConfig(), "joined-server",
                "{server}", resolveDisplayName(currentServerName()));
    }

    public void heartbeat() {
        if (!repository.isConnected()) {
            return;
        }
        String serverId = currentServerName();
        if (serverId == null || serverId.isBlank()) {
            return;
        }
        repository.heartbeat(serverId, resolveDisplayName(serverId));
    }

    public FileConfiguration getConfig() {
        return plugin.getCrossServerConfig();
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public record BorderSettings(
            boolean enabled,
            String worldName,
            double minX,
            double maxX,
            double minZ,
            double maxZ,
            double arrivalPadding,
            Map<BorderDirection, String> links
    ) {
        static BorderSettings disabled() {
            return new BorderSettings(false, "world", 0, 0, 0, 0, 5, Map.of());
        }

        static BorderSettings from(ConfigurationSection section) {
            Map<BorderDirection, String> links = new HashMap<>();
            ConfigurationSection linkSection = section.getConfigurationSection("links");
            if (linkSection != null) {
                for (BorderDirection direction : BorderDirection.values()) {
                    String key = direction.name().toLowerCase();
                    ConfigurationSection entry = linkSection.getConfigurationSection(key);
                    String server = entry != null ? entry.getString("server") : linkSection.getString(key);
                    if (server != null && !server.isBlank()) {
                        links.put(direction, server);
                    }
                }
            }
            return new BorderSettings(
                    section.getBoolean("enabled", false),
                    section.getString("world", "world"),
                    section.getDouble("min-x", -500),
                    section.getDouble("max-x", 500),
                    section.getDouble("min-z", -500),
                    section.getDouble("max-z", 500),
                    section.getDouble("arrival-padding", 10),
                    links);
        }

        String linkedServer(BorderDirection direction) {
            return links.get(direction);
        }
    }
}
