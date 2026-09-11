package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.JedisPubSub;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class RedisService {

    private static final String CHANNEL_PATTERN = "rarutils:*";

    private final RarUtils plugin;
    private JedisPool pool;
    private Jedis pubSubConnection;
    private Thread pubSubThread;
    private volatile JedisPubSub pubSub;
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
            DatabaseService database = plugin.getDatabaseService();
            String host = database.getRedisHost();
            int port = database.getRedisPort();
            int db = database.getRedisDatabase();
            int timeout = Math.toIntExact(database.getRedisTimeout());
            String password = database.getRedisPassword();
            String auth = password == null || password.isBlank() ? null : password;

            JedisPoolConfig poolConfig = new JedisPoolConfig();
            poolConfig.setMaxTotal(8);
            pool = new JedisPool(poolConfig, host, port, timeout, auth, db);

            try (Jedis jedis = pool.getResource()) {
                jedis.ping();
            }

            pubSubConnection = new Jedis(host, port, timeout);
            if (auth != null) {
                pubSubConnection.auth(auth);
            }
            pubSubConnection.select(db);

            pubSub = new JedisPubSub() {
                @Override
                public void onPMessage(String pattern, String channel, String message) {
                    Consumer<String> handler = channelHandlers.get(channel);
                    if (handler != null) {
                        handler.accept(message);
                    }
                }
            };
            pubSubThread = new Thread(() -> {
                try {
                    pubSubConnection.psubscribe(pubSub, CHANNEL_PATTERN);
                } catch (Exception ex) {
                    plugin.getLogger().warning("Redis pub/sub stopped: " + ex.getMessage());
                }
            }, "RarUtils-Redis-PubSub");
            pubSubThread.setDaemon(true);
            pubSubThread.start();

            plugin.getLogger().info("Connected to Redis at " + host);
        } catch (Exception ex) {
            DatabaseService database = plugin.getDatabaseService();
            String host = database.getRedisHost();
            int port = database.getRedisPort();
            plugin.getLogger().warning("Redis unavailable at " + host + ":" + port
                    + " — cross-server live sync disabled (local SQLite still works)");
            shutdown();
        }
    }

    public void shutdown() {
        channelHandlers.clear();
        if (pubSub != null && pubSub.isSubscribed()) {
            try {
                pubSub.punsubscribe();
            } catch (Exception ignored) {
            }
        }
        pubSub = null;
        if (pubSubThread != null) {
            pubSubThread.interrupt();
            pubSubThread = null;
        }
        if (pubSubConnection != null) {
            try {
                pubSubConnection.close();
            } catch (Exception ignored) {
            }
            pubSubConnection = null;
        }
        if (pool != null) {
            try {
                pool.close();
            } catch (Exception ignored) {
            }
            pool = null;
        }
    }

    public boolean isConnected() {
        return pool != null && !pool.isClosed();
    }

    public boolean shouldConnect() {
        return plugin.getDatabaseService().isCrossServerEnabled();
    }

    public void publish(String channel, String payload) {
        if (!isConnected()) {
            return;
        }
        try (Jedis jedis = pool.getResource()) {
            jedis.publish(channel, payload);
        }
    }

    public void subscribe(String channel, Consumer<String> handler) {
        if (!isConnected()) {
            return;
        }
        channelHandlers.put(channel, handler);
    }

    public void setEx(String key, long ttlSeconds, String value) {
        if (!isConnected()) {
            return;
        }
        try (Jedis jedis = pool.getResource()) {
            jedis.setex(key, ttlSeconds, value);
        }
    }

    public String get(String key) {
        if (!isConnected()) {
            return null;
        }
        try (Jedis jedis = pool.getResource()) {
            return jedis.get(key);
        }
    }

    public void del(String key) {
        if (!isConnected()) {
            return;
        }
        try (Jedis jedis = pool.getResource()) {
            jedis.del(key);
        }
    }
}
