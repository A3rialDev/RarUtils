package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class CrossServerInventoryRepository {

    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_player_inventory (
                uuid VARCHAR(36) PRIMARY KEY,
                inv_data MEDIUMBLOB NOT NULL,
                ender_data MEDIUMBLOB NOT NULL,
                saved_at BIGINT NOT NULL,
                saved_on VARCHAR(64) NOT NULL
            )
            """;
    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_player_inventory (
                uuid TEXT PRIMARY KEY,
                inv_data BLOB NOT NULL,
                ender_data BLOB NOT NULL,
                saved_at INTEGER NOT NULL,
                saved_on TEXT NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final JdbcConnections jdbc;

    public CrossServerInventoryRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.asyncExecutor = asyncExecutor;
        this.jdbc = new JdbcConnections(plugin);
    }

    public void connect() throws Exception {
        jdbc.connect();
        jdbc.run(connection -> {
            try (Statement st = connection.createStatement()) {
                st.executeUpdate(jdbc.isMysql() ? CREATE_MYSQL : CREATE_SQLITE);
            }
        });
    }

    public void close() {
        jdbc.close();
    }

    public boolean isConnected() {
        return jdbc.isOpen();
    }

    public void save(UUID uuid, byte[] invData, byte[] enderData, String serverName) {
        asyncExecutor.runAsync(() -> {
            try {
                jdbc.run(connection -> {
                    String sql = jdbc.isMysql() ? """
                            INSERT INTO rarutils_player_inventory (uuid, inv_data, ender_data, saved_at, saved_on)
                            VALUES (?, ?, ?, ?, ?)
                            ON DUPLICATE KEY UPDATE inv_data=VALUES(inv_data), ender_data=VALUES(ender_data),
                                saved_at=VALUES(saved_at), saved_on=VALUES(saved_on)
                            """ : """
                            INSERT INTO rarutils_player_inventory (uuid, inv_data, ender_data, saved_at, saved_on)
                            VALUES (?, ?, ?, ?, ?)
                            ON CONFLICT(uuid) DO UPDATE SET inv_data=excluded.inv_data,
                                ender_data=excluded.ender_data, saved_at=excluded.saved_at, saved_on=excluded.saved_on
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(sql)) {
                        ps.setString(1, uuid.toString());
                        ps.setBytes(2, invData);
                        ps.setBytes(3, enderData);
                        ps.setLong(4, System.currentTimeMillis());
                        ps.setString(5, serverName);
                        ps.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save inventory for " + uuid, ex);
            }
        });
    }

    public CompletableFuture<Optional<InventorySnapshot>> load(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement ps = connection.prepareStatement(
                            "SELECT inv_data, ender_data FROM rarutils_player_inventory WHERE uuid = ?")) {
                        ps.setString(1, uuid.toString());
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                return Optional.of(new InventorySnapshot(rs.getBytes("inv_data"), rs.getBytes("ender_data")));
                            }
                        }
                    }
                    return Optional.empty();
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load inventory for " + uuid, ex);
                return Optional.empty();
            }
        });
    }

    public record InventorySnapshot(byte[] invData, byte[] enderData) {}
}
