package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RedisService;
import org.bukkit.Bukkit;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Measures real round-trip latency to each linked server over Redis pub/sub.
 * Used by the RTP region GUI: a region's ping is the viewer's own ping plus
 * the measured server-to-server RTT — "what you'd get if you went there".
 */
public final class ServerPingService {

    private static final String REQUEST_PREFIX = "rarutils:pingreq:";
    private static final String RESPONSE_PREFIX = "rarutils:pingres:";
    private static final String SEP = "";
    private static final long MEASURE_INTERVAL_TICKS = 100L;

    private final RarUtils plugin;
    private final Map<String, Integer> rttMillis = new ConcurrentHashMap<>();
    private int taskId = -1;

    public ServerPingService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        RedisService redis = plugin.getRedisService();
        CrossServerService crossServer = plugin.getCrossServerService();
        if (redis == null || !redis.isConnected() || crossServer == null
                || !crossServer.isCrossServerConfigured()) {
            return;
        }
        String self = normalize(crossServer.currentServerName());

        redis.subscribe(REQUEST_PREFIX + self, payload -> {
            String[] parts = payload.split(SEP, 2);
            if (parts.length == 2) {
                redis.publish(RESPONSE_PREFIX + normalize(parts[0]), self + SEP + parts[1]);
            }
        });
        redis.subscribe(RESPONSE_PREFIX + self, payload -> {
            String[] parts = payload.split(SEP, 2);
            if (parts.length != 2) {
                return;
            }
            try {
                long elapsedNanos = System.nanoTime() - Long.parseLong(parts[1]);
                rttMillis.put(normalize(parts[0]), (int) Math.max(0, elapsedNanos / 1_000_000L));
            } catch (NumberFormatException ignored) {
            }
        });

        taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () ->
                crossServer.getRepository().listServers().thenAccept(servers -> {
                    for (CrossServerRepository.ServerState state : servers) {
                        if (state.serverId() == null || normalize(state.serverId()).equals(self)
                                || !state.isAlive(120_000L)) {
                            continue;
                        }
                        redis.publish(REQUEST_PREFIX + normalize(state.serverId()),
                                self + SEP + System.nanoTime());
                    }
                }), 60L, MEASURE_INTERVAL_TICKS);
    }

    public void shutdown() {
        if (taskId != -1) {
            Bukkit.getScheduler().cancelTask(taskId);
            taskId = -1;
        }
        rttMillis.clear();
    }

    /** RTT to the given server in ms, or null if not measured yet. */
    public Integer rtt(String serverId) {
        if (serverId == null || serverId.isBlank()) {
            return null;
        }
        return rttMillis.get(normalize(serverId));
    }

    private static String normalize(String serverId) {
        return serverId == null ? "" : serverId.trim().toLowerCase(Locale.ROOT);
    }
}
