package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.social.PlayerPresenceRepository;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class CrossServerSessionService {

    private static final String SESSION_PREFIX = "rarutils:session:";
    private static final String ALLOW_TRANSFER_PREFIX = "rarutils:transfer-allow:";
    private static final String MOVING_PREFIX = "rarutils:moving:";
    private static final long SESSION_TTL_SECONDS = 90L;
    private static final long ALLOW_TTL_SECONDS = 60L;
    private static final long MOVING_TTL_SECONDS = 30L;
    private static final long SQLITE_STALE_MS = TimeUnit.SECONDS.toMillis(45L);

    private final RarUtils plugin;

    public CrossServerSessionService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void claimSession(Player player) {
        String server = currentServer();
        if (server == null || server.isBlank()) {
            return;
        }
        writeSession(player.getUniqueId(), server);
    }

    public void releaseSession(UUID uuid) {
        RedisService redis = plugin.getRedisService();
        if (redis != null && redis.isConnected()) {
            String key = SESSION_PREFIX + uuid;
            String existing = redis.get(key);
            String server = currentServer();
            if (existing != null && server != null && existing.equalsIgnoreCase(server)) {
                redis.del(key);
            }
        }
    }

    public void refreshOnlineSessions() {
        String server = currentServer();
        if (server == null || server.isBlank()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            writeSession(player.getUniqueId(), server);
        }
    }

    public void markAllowedTransfer(UUID uuid) {
        RedisService redis = plugin.getRedisService();
        if (redis != null && redis.isConnected()) {
            redis.setEx(ALLOW_TRANSFER_PREFIX + uuid, ALLOW_TTL_SECONDS, "1");
        }
    }

    public void markMovingTo(UUID uuid, String targetServer) {
        if (targetServer == null || targetServer.isBlank()) {
            return;
        }
        RedisService redis = plugin.getRedisService();
        if (redis != null && redis.isConnected()) {
            redis.setEx(MOVING_PREFIX + uuid, MOVING_TTL_SECONDS, targetServer.trim().toLowerCase());
        }
    }

    public boolean isLegitimateIncoming(UUID uuid, String targetServer) {
        if (hasAllowedTransfer(uuid)) {
            return true;
        }
        if (isMovingTo(uuid, targetServer)) {
            return true;
        }
        CrossServerRtpService rtp = plugin.getCrossServerRtpService();
        if (rtp != null && rtp.hasPending(uuid)) {
            return true;
        }
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer != null && crossServer.getRepository().hasPendingTransferSync(uuid)) {
            return true;
        }
        return false;
    }

    public Optional<String> findActiveSession(UUID uuid) {
        RedisService redis = plugin.getRedisService();
        if (redis != null && redis.isConnected()) {
            String value = redis.get(SESSION_PREFIX + uuid);
            if (value != null && !value.isBlank()) {
                return Optional.of(value.trim());
            }
        }
        if (plugin.getPlayerPresenceService() == null) {
            return Optional.empty();
        }
        PlayerPresenceRepository repository = plugin.getPlayerPresenceService().getRepository();
        Optional<PlayerPresenceRepository.PresenceRecord> record = repository.findByUuid(uuid).join();
        if (record.isEmpty()) {
            return Optional.empty();
        }
        PlayerPresenceRepository.PresenceRecord presence = record.get();
        if (System.currentTimeMillis() - presence.updatedAtMillis() > SQLITE_STALE_MS) {
            return Optional.empty();
        }
        return Optional.of(presence.server());
    }

    public Optional<String> findMovingTarget(UUID uuid) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return Optional.empty();
        }
        String moving = redis.get(MOVING_PREFIX + uuid);
        if (moving == null || moving.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(moving.trim());
    }

    public boolean shouldBlockDuplicateLogin(UUID uuid, String targetServer) {
        Optional<String> active = findActiveSession(uuid);
        if (active.isEmpty()) {
            return false;
        }
        String other = active.get();
        if (other.equalsIgnoreCase(targetServer)) {
            return false;
        }
        return !isLegitimateIncoming(uuid, targetServer);
    }

    private void writeSession(UUID uuid, String server) {
        RedisService redis = plugin.getRedisService();
        if (redis != null && redis.isConnected()) {
            redis.setEx(SESSION_PREFIX + uuid, SESSION_TTL_SECONDS, server);
        }
    }

    private boolean hasAllowedTransfer(UUID uuid) {
        RedisService redis = plugin.getRedisService();
        return redis != null && redis.isConnected() && redis.get(ALLOW_TRANSFER_PREFIX + uuid) != null;
    }

    private boolean isMovingTo(UUID uuid, String targetServer) {
        if (targetServer == null || targetServer.isBlank()) {
            return false;
        }
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return false;
        }
        String moving = redis.get(MOVING_PREFIX + uuid);
        return moving != null && moving.equalsIgnoreCase(targetServer.trim());
    }

    private String currentServer() {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer != null) {
            String name = crossServer.currentServerName();
            if (name != null && !name.isBlank()) {
                return name.trim();
            }
        }
        return plugin.getDatabaseService().getServerName();
    }
}
