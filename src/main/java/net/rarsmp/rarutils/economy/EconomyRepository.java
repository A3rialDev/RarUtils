package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class EconomyRepository {

    private static final String CREATE = """
            CREATE TABLE IF NOT EXISTS rarutils_economy (
                uuid TEXT PRIMARY KEY,
                username TEXT NOT NULL,
                balance REAL NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final File databaseFile;
    private Connection connection;

    public EconomyRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.asyncExecutor = asyncExecutor;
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
                plugin.getLogger().log(Level.WARNING, "Failed to close economy SQLite connection", ex);
            }
            connection = null;
        }
    }

    public CompletableFuture<Optional<Double>> loadBalance(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT balance FROM rarutils_economy WHERE uuid = ?")) {
                statement.setString(1, uuid.toString());
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        return Optional.of(resultSet.getDouble("balance"));
                    }
                }
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to load economy balance", ex);
            }
            return Optional.empty();
        });
    }

    public void createAccount(UUID uuid, String username, double balance) {
        asyncExecutor.runAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT OR IGNORE INTO rarutils_economy(uuid, username, balance, updated_at) VALUES(?, ?, ?, ?)")) {
                statement.setString(1, uuid.toString());
                statement.setString(2, username);
                statement.setDouble(3, balance);
                statement.setLong(4, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to create economy account", ex);
            }
        });
    }

    public void saveBalance(UUID uuid, String username, double balance) {
        asyncExecutor.runAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    """
                            INSERT INTO rarutils_economy(uuid, username, balance, updated_at)
                            VALUES(?, ?, ?, ?)
                            ON CONFLICT(uuid) DO UPDATE SET
                                username = excluded.username,
                                balance = excluded.balance,
                                updated_at = excluded.updated_at
                            """)) {
                statement.setString(1, uuid.toString());
                statement.setString(2, username);
                statement.setDouble(3, balance);
                statement.setLong(4, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to save economy balance", ex);
            }
        });
    }
}
