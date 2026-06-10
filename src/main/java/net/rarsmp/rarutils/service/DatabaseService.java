package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.Debug;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;

public final class DatabaseService {

    private final RarUtils plugin;
    private File databaseFile;
    private FileConfiguration databaseConfig;
    private String type;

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
                plugin.getLogger().info("database.yml active — MYSQL (" + host + "/" + database + ")");
                Debug.log(plugin, "MySQL connection configured for " + host);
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
        Debug.log(plugin, "Database disconnected.");
    }

    public FileConfiguration getConfig() {
        return databaseConfig;
    }

    public String getType() {
        return type;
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

}
