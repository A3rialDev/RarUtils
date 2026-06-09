package net.rarsmp.rarutils.storage;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.logging.Level;

public final class YamlBlobStore {

    private static final String CREATE = """
            CREATE TABLE IF NOT EXISTS rarutils_yaml_data (
                namespace TEXT PRIMARY KEY,
                content TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final File databaseFile;
    private Connection connection;

    public YamlBlobStore(RarUtils plugin) {
        this.plugin = plugin;
        String fileName = plugin.getDatabaseService().getConfig().getString("sqlite.file", "rarsmp.db");
        this.databaseFile = new File(plugin.getDataFolder(), fileName);
    }

    public void connect() throws Exception {
        if (!databaseFile.getParentFile().exists()) {
            databaseFile.getParentFile().mkdirs();
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        try (PreparedStatement statement = connection.prepareStatement(CREATE)) {
            statement.executeUpdate();
        }
    }

    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to close yaml blob store", ex);
            }
            connection = null;
        }
    }

    public YamlConfiguration loadYaml(String namespace, String... legacyPaths) {
        Optional<String> stored = read(namespace);
        if (stored.isPresent() && !stored.get().isBlank()) {
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.loadFromString(stored.get());
                return yaml;
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to parse stored data for " + namespace, ex);
            }
        }

        for (String legacyPath : legacyPaths) {
            File legacy = new File(plugin.getDataFolder(), legacyPath);
            if (!legacy.exists()) {
                continue;
            }
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(legacy);
            saveYamlSync(namespace, yaml);
            archiveLegacy(legacy);
            plugin.getLogger().info("Migrated " + legacyPath + " into database (" + namespace + ")");
            return yaml;
        }
        return new YamlConfiguration();
    }

    public void saveYamlAsync(String namespace, FileConfiguration config, String debounceKey) {
        plugin.getAsyncExecutor().debouncedSave(debounceKey, () -> saveYamlSync(namespace, config));
    }

    public void saveYamlSync(String namespace, FileConfiguration config) {
        try {
            write(namespace, toYamlString(config));
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not save data for " + namespace, ex);
        }
    }

    private Optional<String> read(String namespace) {
        if (connection == null) {
            return Optional.empty();
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT content FROM rarutils_yaml_data WHERE namespace = ?")) {
            statement.setString(1, namespace);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return Optional.ofNullable(result.getString("content"));
                }
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to read stored data for " + namespace, ex);
        }
        return Optional.empty();
    }

    private void write(String namespace, String content) {
        if (connection == null) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement(
                """
                        INSERT INTO rarutils_yaml_data(namespace, content, updated_at)
                        VALUES(?, ?, ?)
                        ON CONFLICT(namespace) DO UPDATE SET
                            content = excluded.content,
                            updated_at = excluded.updated_at
                        """)) {
            statement.setString(1, namespace);
            statement.setString(2, content);
            statement.setLong(3, System.currentTimeMillis());
            statement.executeUpdate();
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to write stored data for " + namespace, ex);
        }
    }

    private static String toYamlString(FileConfiguration config) throws IOException {
        YamlConfiguration yaml = config instanceof YamlConfiguration existing
                ? existing
                : copyToYaml(config);
        File temp = File.createTempFile("rarutils-data-", ".yml");
        try {
            yaml.save(temp);
            return Files.readString(temp.toPath());
        } finally {
            if (!temp.delete()) {
                temp.deleteOnExit();
            }
        }
    }

    private static YamlConfiguration copyToYaml(FileConfiguration config) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (String key : config.getKeys(true)) {
            yaml.set(key, config.get(key));
        }
        return yaml;
    }

    private void archiveLegacy(File legacy) {
        File archiveDir = new File(plugin.getDataFolder(), "data/archive");
        if (!archiveDir.exists()) {
            archiveDir.mkdirs();
        }
        File target = new File(archiveDir, legacy.getName() + ".migrated");
        if (!legacy.renameTo(target)) {
            plugin.getLogger().warning("Could not archive legacy file: " + legacy.getAbsolutePath());
        }
    }
}
