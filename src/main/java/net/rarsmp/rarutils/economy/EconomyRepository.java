package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class EconomyRepository {

    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_economy (
                uuid TEXT PRIMARY KEY,
                username TEXT NOT NULL,
                balance REAL NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """;
    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_economy (
                uuid VARCHAR(36) PRIMARY KEY,
                username VARCHAR(64) NOT NULL,
                balance DOUBLE NOT NULL,
                updated_at BIGINT NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final JdbcConnections jdbc;

    public EconomyRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.asyncExecutor = asyncExecutor;
        this.jdbc = new JdbcConnections(plugin);
    }

    public void connect() throws Exception {
        jdbc.connect();
        jdbc.run(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    jdbc.isMysql() ? CREATE_MYSQL : CREATE_SQLITE)) {
                statement.executeUpdate();
            }
        });
    }

    public void close() {
        jdbc.close();
    }

    public CompletableFuture<Optional<Double>> loadBalance(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT balance FROM rarutils_economy WHERE uuid = ?")) {
                        statement.setString(1, uuid.toString());
                        try (ResultSet resultSet = statement.executeQuery()) {
                            if (resultSet.next()) {
                                return Optional.of(resultSet.getDouble("balance"));
                            }
                        }
                    }
                    return Optional.<Double>empty();
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to load economy balance", ex);
                return Optional.empty();
            }
        });
    }

    public void createAccount(UUID uuid, String username, double balance) {
        asyncExecutor.runAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(jdbc.isMysql()
                            ? "INSERT IGNORE INTO rarutils_economy(uuid, username, balance, updated_at) VALUES(?, ?, ?, ?)"
                            : "INSERT OR IGNORE INTO rarutils_economy(uuid, username, balance, updated_at) VALUES(?, ?, ?, ?)")) {
                        statement.setString(1, uuid.toString());
                        statement.setString(2, username);
                        statement.setDouble(3, balance);
                        statement.setLong(4, System.currentTimeMillis());
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to create economy account", ex);
            }
        });
    }

    public void saveBalance(UUID uuid, String username, double balance) {
        asyncExecutor.runAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(jdbc.isMysql()
                            ? """
                                    INSERT INTO rarutils_economy(uuid, username, balance, updated_at)
                                    VALUES(?, ?, ?, ?)
                                    ON DUPLICATE KEY UPDATE
                                        username = VALUES(username),
                                        balance = VALUES(balance),
                                        updated_at = VALUES(updated_at)
                                    """
                            : """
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
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to save economy balance", ex);
            }
        });
    }
}
