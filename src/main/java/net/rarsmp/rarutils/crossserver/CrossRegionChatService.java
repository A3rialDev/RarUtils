package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class CrossRegionChatService {

    private static final String CHAT_FORMAT = "&#AAAAAA[{server}] &#FFFFFF{player}&#7: &#FFFFFF{message}";
    private static final String REDIS_CHANNEL_PREFIX = "rarutils:chat:";
    private static final long POLL_INTERVAL_TICKS = 20L;
    private static final long CLEANUP_INTERVAL_TICKS = 20L * 60L * 5L;
    private static final long MESSAGE_TTL_MS = TimeUnit.MINUTES.toMillis(10);
    private static final String FIELD_SEP = "\u001f";

    private final RarUtils plugin;
    private final CrossRegionChatRepository repository;
    private long lastSeenId;
    private int pollTaskId = -1;
    private int cleanupTaskId = -1;
    private boolean redisMode;

    public CrossRegionChatService(RarUtils plugin, net.rarsmp.rarutils.util.AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.repository = new CrossRegionChatRepository(plugin, asyncExecutor);
    }

    public void start() throws Exception {
        repository.connect();
        redisMode = useRedis();
        if (redisMode) {
            subscribeRedis();
        } else {
            repository.maxId().thenAccept(id -> lastSeenId = id);
            pollTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::poll, POLL_INTERVAL_TICKS, POLL_INTERVAL_TICKS);
        }
        cleanupTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::cleanup, CLEANUP_INTERVAL_TICKS, CLEANUP_INTERVAL_TICKS);
    }

    public void shutdown() {
        if (pollTaskId != -1) {
            Bukkit.getScheduler().cancelTask(pollTaskId);
            pollTaskId = -1;
        }
        if (cleanupTaskId != -1) {
            Bukkit.getScheduler().cancelTask(cleanupTaskId);
            cleanupTaskId = -1;
        }
        repository.close();
        redisMode = false;
    }

    public void reload() {
        shutdown();
        try {
            start();
        } catch (Exception ex) {
            plugin.getLogger().severe("Failed to restart cross-region chat: " + ex.getMessage());
        }
    }

    public void publish(Player sender, String plainMessage) {
        if (!isEnabled() || plainMessage.isBlank()) {
            return;
        }
        CrossServerService crossServer = plugin.getCrossServerService();
        String serverId = crossServer.currentServerName();
        if (serverId == null || serverId.isBlank()) {
            return;
        }
        String region = chatRegion();
        if (redisMode) {
            RedisService redis = plugin.getRedisService();
            if (redis != null && redis.isConnected()) {
                redis.publish(redisChannel(region), encode(serverId, sender.getUniqueId(), sender.getName(), plainMessage));
                return;
            }
        }
        repository.insert(region, serverId, sender.getUniqueId(), sender.getName(), plainMessage);
    }

    public boolean isEnabled() {
        if (!plugin.getDatabaseService().isCrossServerEnabled()) {
            return false;
        }
        CrossServerService crossServer = plugin.getCrossServerService();
        return crossServer != null && crossServer.isCrossServerConfigured();
    }

    public String chatRegion() {
        String region = plugin.getDatabaseService().getConfig().getString("cross-server.chat.region", "default");
        return region == null || region.isBlank() ? "default" : region.trim();
    }

    private boolean useRedis() {
        RedisService redis = plugin.getRedisService();
        return redis != null && redis.isConnected();
    }

    private void subscribeRedis() {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return;
        }
        String region = chatRegion();
        redis.subscribe(redisChannel(region), payload -> Bukkit.getScheduler().runTask(plugin, () -> {
            DecodedChat decoded = decode(payload);
            if (decoded == null) {
                return;
            }
            CrossServerService crossServer = plugin.getCrossServerService();
            if (crossServer == null) {
                return;
            }
            String localServer = crossServer.currentServerName();
            if (localServer != null && localServer.equalsIgnoreCase(decoded.serverId())) {
                return;
            }
            deliver(decoded.serverId(), decoded.senderName(), decoded.message(), region, crossServer);
        }));
    }

    private void poll() {
        if (!isEnabled() || redisMode) {
            return;
        }
        CrossServerService crossServer = plugin.getCrossServerService();
        String localServer = crossServer.currentServerName();
        if (localServer == null || localServer.isBlank()) {
            return;
        }

        repository.fetchAfter(lastSeenId, localServer).thenAccept(messages ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (messages.isEmpty()) {
                        return;
                    }
                    String localRegion = chatRegion();
                    for (CrossRegionChatRepository.ChatMessage message : messages) {
                        lastSeenId = Math.max(lastSeenId, message.id());
                        deliver(message.serverId(), message.senderName(), message.message(), message.region(), crossServer);
                    }
                }));
    }

    private void deliver(String serverId, String senderName, String message, String messageRegion, CrossServerService crossServer) {
        String displayServer = crossServer.resolveDisplayName(serverId);
        String formatted = CHAT_FORMAT
                .replace("{server}", displayServer)
                .replace("{player}", senderName)
                .replace("{message}", message);
        String localRegion = chatRegion();

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (plugin.getPlayerSettingsService().isEnabled(viewer, "hide-chat")) {
                continue;
            }
            if (plugin.getChatPauseService() != null && plugin.getChatPauseService().isPaused(viewer)) {
                continue;
            }
            if (!canSeeMessage(viewer, messageRegion, localRegion)) {
                continue;
            }
            viewer.sendMessage(TextUtil.parse(formatted));
        }
    }

    private boolean canSeeMessage(Player viewer, String messageRegion, String localRegion) {
        if (viewer.hasPermission("rarutils.chat.crossregion")) {
            return true;
        }
        return messageRegion != null && messageRegion.equalsIgnoreCase(localRegion);
    }

    private void cleanup() {
        if (!repository.isConnected()) {
            return;
        }
        repository.cleanupOld(System.currentTimeMillis() - MESSAGE_TTL_MS);
    }

    private static String redisChannel(String region) {
        return REDIS_CHANNEL_PREFIX + region.toLowerCase();
    }

    private static String encode(String serverId, UUID senderUuid, String senderName, String message) {
        return serverId + FIELD_SEP + senderUuid + FIELD_SEP + senderName + FIELD_SEP + message;
    }

    private static DecodedChat decode(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        String[] parts = payload.split(FIELD_SEP, 4);
        if (parts.length < 4) {
            return null;
        }
        return new DecodedChat(parts[0], parts[2], parts[3]);
    }

    private record DecodedChat(String serverId, String senderName, String message) {
    }
}
