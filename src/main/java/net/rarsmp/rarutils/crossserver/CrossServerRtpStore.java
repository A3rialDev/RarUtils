package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RedisService;

import java.util.UUID;
import java.util.function.Consumer;

public final class CrossServerRtpStore {

    private static final long TTL_SECONDS = 30L;
    private static final String KEY_PREFIX = "rarutils:rtp:";
    private static final String NOTIFY_PREFIX = "rarutils:rtp:notify:";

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

    private static String key(UUID uuid) {
        return KEY_PREFIX + uuid;
    }

    private static String notifyChannel(String serverId) {
        return NOTIFY_PREFIX + serverId.trim().toLowerCase();
    }
}
