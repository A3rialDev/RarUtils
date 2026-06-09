package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.Debug;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

public final class DatabaseService {

    private final RarUtils plugin;
    private FileConfiguration databaseConfig;
    private String type;

    public DatabaseService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        databaseConfig = ConfigLoader.load(plugin, "database.yml");
        type = databaseConfig.getString("TYPE", "SQLITE").toUpperCase();
        Debug.log(plugin, "Database type set to " + type);
    }

    public void connect() {
        switch (type) {
            case "MYSQL" -> Debug.log(plugin, "MySQL connection configured for "
                    + databaseConfig.getString("mysql.host", "localhost"));
            case "REDIS" -> Debug.log(plugin, "Redis connection configured for "
                    + databaseConfig.getString("redis.host", "localhost"));
            default -> Debug.log(plugin, "SQLite file: " + databaseConfig.getString("sqlite.file", "rarsmp.db"));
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

    public String getServerName() {
        return databaseConfig.getString("cross-server.server-name", "");
    }

    public ConfigurationSection getRtpRegions() {
        return databaseConfig.getConfigurationSection("cross-server.rtp.regions");
    }

    public ConfigurationSection getSpawnServers() {
        return databaseConfig.getConfigurationSection("cross-server.spawn.servers");
    }
}
