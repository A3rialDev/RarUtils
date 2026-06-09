package net.rarsmp.rarutils.service;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import io.lettuce.core.pubsub.api.sync.RedisPubSubCommands;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;

public final class RedisService {

    private final RarUtils plugin;
    private RedisClient client;
    private StatefulRedisConnection<String, String> connection;
    private StatefulRedisPubSubConnection<String, String> pubSubConnection;
    private final Map<String, Consumer<String>> channelHandlers = new ConcurrentHashMap<>();

    public RedisService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void connect() {
        if (!shouldConnect()) {
            return;
        }
        shutdown();
        try {
            FileConfiguration config = plugin.getDatabaseService().getConfig();
            RedisURI.Builder builder = RedisURI.builder()
                    .withHost(config.getString("redis.host", "localhost"))
                    .withPort(config.getInt("redis.port", 6379))
                    .withDatabase(config.getInt("redis.database", 0))
                    .withTimeout(Duration.ofMillis(config.getLong("redis.timeout", 5000L)));
            String password = config.getString("redis.password", "");
            if (password != null && !password.isBlank()) {
                builder.withPassword(password.toCharArray());
            }
            client = RedisClient.create(builder.build());
            connection = client.connect();
            pubSubConnection = client.connectPubSub();
            pubSubConnection.addListener(new io.lettuce.core.pubsub.RedisPubSubAdapter<>() {
                @Override
                public void message(String channel, String message) {
                    Consumer<String> handler = channelHandlers.get(channel);
                    if (handler != null) {
                        handler.accept(message);
                    }
                }
            });
            plugin.getLogger().info("Connected to Redis at " + config.getString("redis.host", "localhost"));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to connect to Redis — falling back to SQLite sync", ex);
            shutdown();
        }
    }

    public void shutdown() {
        channelHandlers.clear();
        if (pubSubConnection != null) {
            try {
                pubSubConnection.close();
            } catch (Exception ignored) {
            }
            pubSubConnection = null;
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (Exception ignored) {
            }
            connection = null;
        }
        if (client != null) {
            try {
                client.shutdown();
            } catch (Exception ignored) {
            }
            client = null;
        }
    }

    public boolean isConnected() {
        return connection != null && connection.isOpen();
    }

    public boolean shouldConnect() {
        if (!plugin.getDatabaseService().isCrossServerEnabled()) {
            return false;
        }
        FileConfiguration config = plugin.getDatabaseService().getConfig();
        return config.getBoolean("redis.enabled", true);
    }

    public void publish(String channel, String payload) {
        if (!isConnected()) {
            return;
        }
        connection.sync().publish(channel, payload);
    }

    public void subscribe(String channel, Consumer<String> handler) {
        if (!isConnected() || pubSubConnection == null) {
            return;
        }
        channelHandlers.put(channel, handler);
        RedisPubSubCommands<String, String> commands = pubSubConnection.sync();
        commands.subscribe(channel);
    }

    public void setEx(String key, long ttlSeconds, String value) {
        if (!isConnected()) {
            return;
        }
        sync().setex(key, ttlSeconds, value);
    }

    public String get(String key) {
        if (!isConnected()) {
            return null;
        }
        return sync().get(key);
    }

    public void del(String key) {
        if (!isConnected()) {
            return;
        }
        sync().del(key);
    }

    private RedisCommands<String, String> sync() {
        return connection.sync();
    }
}
