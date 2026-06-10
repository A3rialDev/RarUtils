package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RedisService;

import java.util.UUID;
import java.util.function.Consumer;

public final class CrossServerRtpStore {

    private static final long TTL_SECONDS = 30L;
    private static final String KEY_PREFIX = "rarutils:rtp:";
    private static final String NOTIFY_PREFIX = "rarutils:rtp:notify:";
    private static final String PREPARE_PREFIX = "rarutils:rtp:prepare:";
    private static final String READY_PREFIX = "rarutils:rtp:ready:";
    private static final String CANCEL_PREFIX = "rarutils:rtp:cancelprep:";
    private static final String SEP = "\u001f";

    public record ReadyResponse(UUID playerUuid, boolean ok, int x, int z) {
    }

    private final RarUtils plugin;

    public CrossServerRtpStore(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isAvailable() {
        RedisService redis = plugin.getRedisService();
        return redis != null && redis.isConnected();
    }

    public void save(CrossServerRtpPending pending) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return;
        }
        String key = key(pending.playerUuid());
        redis.setEx(key, TTL_SECONDS, pending.serialize());
        redis.publish(notifyChannel(pending.targetServer()), pending.playerUuid().toString());
    }

    public CrossServerRtpPending peek(UUID playerUuid) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return null;
        }
        String raw = redis.get(key(playerUuid));
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return CrossServerRtpPending.deserialize(raw);
    }

    public CrossServerRtpPending take(UUID playerUuid) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return null;
        }
        String key = key(playerUuid);
        String raw = redis.get(key);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        redis.del(key);
        return CrossServerRtpPending.deserialize(raw);
    }

    public void subscribeArrivals(String serverId, Consumer<UUID> handler) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || serverId == null || serverId.isBlank()) {
            return;
        }
        redis.subscribe(notifyChannel(serverId), payload -> {
            try {
                handler.accept(UUID.fromString(payload.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        });
    }

    public void publishPrepare(CrossServerRtpPrepare request) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || request.targetServer() == null || request.targetServer().isBlank()) {
            return;
        }
        redis.publish(PREPARE_PREFIX + normalize(request.targetServer()), request.serialize());
    }

    public void subscribePrepare(String serverId, Consumer<CrossServerRtpPrepare> handler) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || serverId == null || serverId.isBlank()) {
            return;
        }
        redis.subscribe(PREPARE_PREFIX + normalize(serverId), payload -> {
            CrossServerRtpPrepare request = CrossServerRtpPrepare.deserialize(payload);
            if (request != null) {
                handler.accept(request);
            }
        });
    }

    public void publishReady(String originServer, UUID playerUuid, boolean ok, int x, int z) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || originServer == null || originServer.isBlank()) {
            return;
        }
        redis.publish(READY_PREFIX + normalize(originServer),
                playerUuid + SEP + (ok ? "1" : "0") + SEP + x + SEP + z);
    }

    public void subscribeReady(String serverId, Consumer<ReadyResponse> handler) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || serverId == null || serverId.isBlank()) {
            return;
        }
        redis.subscribe(READY_PREFIX + normalize(serverId), payload -> {
            String[] parts = payload.split(SEP, -1);
            if (parts.length < 4) {
                return;
            }
            try {
                handler.accept(new ReadyResponse(
                        UUID.fromString(parts[0]),
                        "1".equals(parts[1]),
                        Integer.parseInt(parts[2]),
                        Integer.parseInt(parts[3])));
            } catch (IllegalArgumentException ignored) {
            }
        });
    }

    public void publishCancelPrepare(String targetServer, UUID playerUuid) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || targetServer == null || targetServer.isBlank()) {
            return;
        }
        redis.publish(CANCEL_PREFIX + normalize(targetServer), playerUuid.toString());
    }

    public void subscribeCancelPrepare(String serverId, Consumer<UUID> handler) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected() || serverId == null || serverId.isBlank()) {
            return;
        }
        redis.subscribe(CANCEL_PREFIX + normalize(serverId), payload -> {
            try {
                handler.accept(UUID.fromString(payload.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        });
    }

    private static String normalize(String serverId) {
        return serverId.trim().toLowerCase();
    }

    private static String key(UUID uuid) {
        return KEY_PREFIX + uuid;
    }

    private static String notifyChannel(String serverId) {
        return NOTIFY_PREFIX + serverId.trim().toLowerCase();
    }
}
