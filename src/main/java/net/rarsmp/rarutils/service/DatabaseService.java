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
        if (!plugin.getFeatureManager().isEnabled("crossserver")) {
            return false;
        }
        return databaseConfig.getBoolean("cross-server.enabled", false);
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
