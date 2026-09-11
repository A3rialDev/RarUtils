package net.rarsmp.rarutils.service;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.Debug;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Level;

public final class DatabaseService {

    private final RarUtils plugin;
    private File databaseFile;
    private FileConfiguration databaseConfig;
    private String type;
    private HikariDataSource mysqlPool;

    public DatabaseService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        databaseFile = new File(plugin.getDataFolder(), "database.yml");
        databaseConfig = ConfigLoader.load(plugin, "database.yml");
        type = databaseConfig.getString("TYPE", "SQLITE").toUpperCase();
        Debug.log(plugin, "Database type set to " + type);
    }

    public void connect() {
        switch (type) {
            case "MYSQL" -> {
                String host = databaseConfig.getString("mysql.host", "localhost");
                String database = databaseConfig.getString("mysql.database", "rarsmp");
                try {
                    initMysqlPool();
                    try (Connection connection = mysqlPool.getConnection()) {
                        plugin.getLogger().info("database.yml active — MYSQL (" + host + "/" + database
                                + ") | HikariCP pool ready");
                        Debug.log(plugin, "MySQL connection pool ready for " + host);
                    }
                } catch (SQLException ex) {
                    shutdownMysqlPool();
                    plugin.getLogger().log(Level.SEVERE,
                            "Could not connect to MySQL at " + host + "/" + database
                                    + " — falling back to SQLITE", ex);
                    type = "SQLITE";
                }
            }
            case "REDIS" -> {
                String host = getRedisHost();
                plugin.getLogger().info("database.yml active — REDIS (" + host + ")");
                Debug.log(plugin, "Redis connection configured for " + host);
            }
            default -> {
                String file = databaseConfig.getString("sqlite.file", "rarsmp.db");
                boolean crossServer = isCrossServerEnabled();
                plugin.getLogger().info("database.yml active — SQLITE (" + file + ")"
                        + " | Cross-server: " + (crossServer ? "enabled" : "disabled"));
                Debug.log(plugin, "SQLite file: " + file);
            }
        }
    }

    public void disconnect() {
        shutdownMysqlPool();
        Debug.log(plugin, "Database disconnected.");
    }

    public FileConfiguration getConfig() {
        return databaseConfig;
    }

    public String getType() {
        return type;
    }

    public boolean isMysql() {
        return "MYSQL".equals(type);
    }

    public boolean isMysqlPoolReady() {
        return mysqlPool != null && !mysqlPool.isClosed();
    }

    public Connection openSqliteConnection() throws SQLException {
        String fileName = databaseConfig.getString("sqlite.file", "rarsmp.db");
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }
        return DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
    }

    public void withConnection(JdbcConnections.SqlAction action) throws Exception {
        if (!isMysqlPoolReady()) {
            throw new SQLException("MySQL pool is not initialized");
        }
        try (Connection connection = mysqlPool.getConnection()) {
            action.run(connection);
        }
    }

    public <T> T queryConnection(JdbcConnections.SqlQuery<T> action) throws Exception {
        if (!isMysqlPoolReady()) {
            throw new SQLException("MySQL pool is not initialized");
        }
        try (Connection connection = mysqlPool.getConnection()) {
            return action.run(connection);
        }
    }

    public boolean isCrossServerEnabled() {
        return databaseConfig.getBoolean("cross-server.enabled", false);
    }

    public String getRedisHost() {
        return databaseConfig.getString("cross-server.redis.host",
                databaseConfig.getString("redis.host", "localhost"));
    }

    public int getRedisPort() {
        return databaseConfig.getInt("cross-server.redis.port",
                databaseConfig.getInt("redis.port", 6379));
    }

    public String getRedisPassword() {
        return databaseConfig.getString("cross-server.redis.password",
                databaseConfig.getString("redis.password", ""));
    }

    public int getRedisDatabase() {
        return databaseConfig.getInt("cross-server.redis.database",
                databaseConfig.getInt("redis.database", 0));
    }

    public long getRedisTimeout() {
        return databaseConfig.getLong("cross-server.redis.timeout",
                databaseConfig.getLong("redis.timeout", 5000L));
    }

    public void setCrossServerEnabled(boolean enabled) throws IOException {
        databaseConfig.set("cross-server.enabled", enabled);
        if (databaseFile == null) {
            databaseFile = new File(plugin.getDataFolder(), "database.yml");
        }
        if (databaseConfig instanceof YamlConfiguration yaml) {
            yaml.save(databaseFile);
        } else {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("TYPE", databaseConfig.getString("TYPE", "SQLITE"));
            yaml.set("mysql", databaseConfig.getConfigurationSection("mysql"));
            yaml.set("sqlite", databaseConfig.getConfigurationSection("sqlite"));
            yaml.set("redis", databaseConfig.getConfigurationSection("redis"));
            yaml.set("cross-server", databaseConfig.getConfigurationSection("cross-server"));
            yaml.save(databaseFile);
            databaseConfig = yaml;
        }
    }

    public String getServerName() {
        return databaseConfig.getString("cross-server.server-name", "");
    }

    public String getServerDisplayName() {
        String configured = databaseConfig.getString("cross-server.display-name", "");
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        return getServerName();
    }

    public java.util.Map<String, String> getServerDisplayNames() {
        org.bukkit.configuration.ConfigurationSection section =
                databaseConfig.getConfigurationSection("cross-server.display-names");
        if (section == null) return java.util.Map.of();
        java.util.Map<String, String> result = new java.util.HashMap<>();
        for (String key : section.getKeys(false)) {
            String value = section.getString(key);
            if (value != null && !value.isBlank()) {
                result.put(key.toLowerCase(java.util.Locale.ROOT), value.trim());
            }
        }
        return result;
    }

    private void initMysqlPool() {
        shutdownMysqlPool();

        String host = databaseConfig.getString("mysql.host", "localhost");
        int port = databaseConfig.getInt("mysql.port", 3306);
        String database = databaseConfig.getString("mysql.database", "rarsmp");
        boolean useSsl = databaseConfig.getBoolean("mysql.use-ssl", false);
        int poolSize = databaseConfig.getInt("mysql.pool-size", 10);

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database);
        config.setUsername(databaseConfig.getString("mysql.username", "root"));
        config.setPassword(databaseConfig.getString("mysql.password", ""));
        config.setMaximumPoolSize(Math.max(1, poolSize));
        config.setMinimumIdle(1);
        config.setPoolName("RarUtils-MySQL");
        config.setConnectionTimeout(10_000L);
        config.setValidationTimeout(5_000L);
        config.setIdleTimeout(300_000L);
        config.setMaxLifetime(600_000L);
        config.setKeepaliveTime(120_000L);
        config.setConnectionTestQuery("SELECT 1");
        config.addDataSourceProperty("useSSL", String.valueOf(useSsl));
        config.addDataSourceProperty("characterEncoding", "utf8");
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        mysqlPool = new HikariDataSource(config);
    }

    private void shutdownMysqlPool() {
        if (mysqlPool != null) {
            mysqlPool.close();
            mysqlPool = null;
        }
    }
}
