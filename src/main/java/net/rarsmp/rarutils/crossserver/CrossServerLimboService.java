package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CrossServerLimboService {

    private final RarUtils plugin;
    private final AtomicBoolean restarting = new AtomicBoolean(false);

    public CrossServerLimboService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markRestarting() {
        restarting.set(true);
    }

    public void clearRestarting() {
        restarting.set(false);
    }

    public boolean isRestarting() {
        return restarting.get();
    }

    public boolean isConfigured() {
        String limbo = limboServerName();
        return limbo != null && !limbo.isBlank() && plugin.getDatabaseService().isCrossServerEnabled();
    }

    public boolean isLimboServer() {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null) {
            return false;
        }
        String limbo = limboServerName();
        String current = crossServer.currentServerName();
        return limbo != null && current != null && limbo.equalsIgnoreCase(current);
    }

    public void broadcastRestartWarning() {
        // Silent — proxy LimboBar shows the waiting action bar.
    }

    public void evacuateLocalPlayers(boolean restartingShutdown) {
        if (!isConfigured()) {
            return;
        }
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null || !crossServer.isCrossServerConfigured() || isLimboServer()) {
            return;
        }
        String limbo = limboServerName();
        String origin = crossServer.currentServerName();
        if (limbo == null || origin == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            Location location = player.getLocation();
            crossServer.getRepository().saveLimboReturnSync(
                    player.getUniqueId(),
                    origin,
                    location.getWorld().getName(),
                    location.getX(),
                    location.getY(),
                    location.getZ(),
                    location.getYaw(),
                    location.getPitch());

            crossServer.connectPlayer(player, limbo);
        }
    }

    public void onServerCameOnline(String originServerId) {
        if (!isConfigured() || !isLimboServer() || originServerId == null || originServerId.isBlank()) {
            return;
        }
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null) {
            return;
        }
        crossServer.getRepository().listLimboReturnsForOrigin(originServerId).thenAccept(rows ->
                Bukkit.getScheduler().runTask(plugin, () -> returnWaitingPlayers(rows, originServerId)));
    }

    public void handleLimboJoin(Player player) {
        // Silent — proxy LimboBar handles waiting UI.
    }

    private void returnWaitingPlayers(List<CrossServerRepository.LimboReturn> rows, String originServerId) {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null) {
            return;
        }
        for (CrossServerRepository.LimboReturn row : rows) {
            Player player = Bukkit.getPlayer(row.uuid());
            if (player == null || !player.isOnline()) {
                continue;
            }
            crossServer.connectPlayer(player, originServerId);
        }
    }

    public Location resolveReturnLocation(CrossServerRepository.LimboReturn record) {
        World world = Bukkit.getWorld(record.world());
        if (world == null) {
            return null;
        }
        return new Location(world, record.x(), record.y(), record.z(), record.yaw(), record.pitch());
    }

    private String limboServerName() {
        return plugin.getDatabaseService().getConfig().getString("cross-server.limbo-server", "");
    }
}
