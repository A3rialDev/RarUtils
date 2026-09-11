package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class CrossServerRepository {

    private static final String CREATE_REGISTRY_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_server_registry (
                server_id TEXT PRIMARY KEY,
                display_name TEXT,
                last_seen INTEGER NOT NULL,
                plugin_version TEXT
            )
            """;
    private static final String CREATE_REGISTRY_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_server_registry (
                server_id VARCHAR(64) PRIMARY KEY,
                display_name VARCHAR(255),
                last_seen BIGINT NOT NULL,
                plugin_version VARCHAR(64)
            )
            """;
    private static final String CREATE_TRANSFER_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_pending_transfer (
                uuid TEXT PRIMARY KEY,
                world TEXT NOT NULL,
                x REAL NOT NULL,
                y REAL NOT NULL,
                z REAL NOT NULL,
                yaw REAL NOT NULL,
                pitch REAL NOT NULL,
                direction TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """;
    private static final String CREATE_TRANSFER_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_pending_transfer (
                uuid VARCHAR(36) PRIMARY KEY,
                world VARCHAR(255) NOT NULL,
                x DOUBLE NOT NULL,
                y DOUBLE NOT NULL,
                z DOUBLE NOT NULL,
                yaw DOUBLE NOT NULL,
                pitch DOUBLE NOT NULL,
                direction VARCHAR(16) NOT NULL,
                created_at BIGINT NOT NULL
            )
            """;
    private static final String CREATE_LIMBO_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_limbo_return (
                uuid TEXT PRIMARY KEY,
                origin_server TEXT NOT NULL,
                world TEXT NOT NULL,
                x REAL NOT NULL,
                y REAL NOT NULL,
                z REAL NOT NULL,
                yaw REAL NOT NULL,
                pitch REAL NOT NULL,
                queued_at INTEGER NOT NULL
            )
            """;
    private static final String CREATE_LIMBO_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_limbo_return (
                uuid VARCHAR(36) PRIMARY KEY,
                origin_server VARCHAR(64) NOT NULL,
                world VARCHAR(255) NOT NULL,
                x DOUBLE NOT NULL,
                y DOUBLE NOT NULL,
                z DOUBLE NOT NULL,
                yaw DOUBLE NOT NULL,
                pitch DOUBLE NOT NULL,
                queued_at BIGINT NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final JdbcConnections jdbc;

    public CrossServerRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.asyncExecutor = asyncExecutor;
        this.jdbc = new JdbcConnections(plugin);
    }

    public void connect() throws Exception {
        jdbc.connect();
        jdbc.run(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate(jdbc.isMysql() ? CREATE_REGISTRY_MYSQL : CREATE_REGISTRY_SQLITE);
                statement.executeUpdate(jdbc.isMysql() ? CREATE_TRANSFER_MYSQL : CREATE_TRANSFER_SQLITE);
                statement.executeUpdate(jdbc.isMysql() ? CREATE_LIMBO_MYSQL : CREATE_LIMBO_SQLITE);
            }
        });
    }

    public void close() {
        jdbc.close();
    }

    public boolean isConnected() {
        return jdbc.isOpen();
    }

    public void heartbeat(String serverId, String displayName) {
        asyncExecutor.runAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(jdbc.isMysql() ? """
                            INSERT INTO rarutils_server_registry (server_id, display_name, last_seen, plugin_version)
                            VALUES (?, ?, ?, ?)
                            ON DUPLICATE KEY UPDATE
                                display_name = VALUES(display_name),
                                last_seen = VALUES(last_seen),
                                plugin_version = VALUES(plugin_version)
                            """ : """
                            INSERT INTO rarutils_server_registry (server_id, display_name, last_seen, plugin_version)
                            VALUES (?, ?, ?, ?)
                            ON CONFLICT(server_id) DO UPDATE SET
                                display_name = excluded.display_name,
                                last_seen = excluded.last_seen,
                                plugin_version = excluded.plugin_version
                            """)) {
                        statement.setString(1, serverId);
                        statement.setString(2, displayName);
                        statement.setLong(3, System.currentTimeMillis());
                        statement.setString(4, plugin.getPluginMeta().getVersion());
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to write server heartbeat", ex);
            }
        });
    }

    public CompletableFuture<List<ServerState>> listServers() {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    List<ServerState> states = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT server_id, display_name, last_seen, plugin_version FROM rarutils_server_registry ORDER BY server_id");
                         ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            states.add(new ServerState(
                                    result.getString("server_id"),
                                    result.getString("display_name"),
                                    result.getLong("last_seen"),
                                    result.getString("plugin_version")));
                        }
                    }
                    return states;
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to list server registry", ex);
                return List.of();
            }
        });
    }

    private String upsertTransferSql() {
        return jdbc.isMysql() ? """
                INSERT INTO rarutils_pending_transfer (uuid, world, x, y, z, yaw, pitch, direction, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    world = VALUES(world),
                    x = VALUES(x),
                    y = VALUES(y),
                    z = VALUES(z),
                    yaw = VALUES(yaw),
                    pitch = VALUES(pitch),
                    direction = VALUES(direction),
                    created_at = VALUES(created_at)
                """ : """
                INSERT INTO rarutils_pending_transfer (uuid, world, x, y, z, yaw, pitch, direction, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    world = excluded.world,
                    x = excluded.x,
                    y = excluded.y,
                    z = excluded.z,
                    yaw = excluded.yaw,
                    pitch = excluded.pitch,
                    direction = excluded.direction,
                    created_at = excluded.created_at
                """;
    }

    public void savePendingTransfer(UUID uuid, PendingTransfer transfer) {
        asyncExecutor.runAsync(() -> {
            try {
                jdbc.run(connection -> bindTransfer(connection, uuid, transfer));
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save pending transfer", ex);
            }
        });
    }

    public void savePendingTransferSync(UUID uuid, PendingTransfer transfer) {
        try {
            jdbc.run(connection -> bindTransfer(connection, uuid, transfer));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save pending transfer", ex);
        }
    }

    public boolean hasPendingTransferSync(UUID uuid) {
        try {
            return jdbc.query(connection -> {
                try (PreparedStatement select = connection.prepareStatement(
                        "SELECT 1 FROM rarutils_pending_transfer WHERE uuid = ? LIMIT 1")) {
                    select.setString(1, uuid.toString());
                    try (ResultSet result = select.executeQuery()) {
                        return result.next();
                    }
                }
            });
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to check pending transfer", ex);
            return false;
        }
    }

    public CompletableFuture<Optional<PendingTransfer>> takePendingTransfer(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement select = connection.prepareStatement(
                            "SELECT world, x, y, z, yaw, pitch, direction FROM rarutils_pending_transfer WHERE uuid = ?")) {
                        select.setString(1, uuid.toString());
                        try (ResultSet result = select.executeQuery()) {
                            if (!result.next()) {
                                return Optional.<PendingTransfer>empty();
                            }
                            BorderDirection direction = BorderDirection.valueOf(result.getString("direction"));
                            PendingTransfer transfer = new PendingTransfer(
                                    result.getString("world"),
                                    result.getDouble("x"),
                                    result.getDouble("y"),
                                    result.getDouble("z"),
                                    result.getFloat("yaw"),
                                    result.getFloat("pitch"),
                                    direction);
                            try (PreparedStatement delete = connection.prepareStatement(
                                    "DELETE FROM rarutils_pending_transfer WHERE uuid = ?")) {
                                delete.setString(1, uuid.toString());
                                delete.executeUpdate();
                            }
                            return Optional.of(transfer);
                        }
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to read pending transfer", ex);
                return Optional.empty();
            }
        });
    }

    private void bindTransfer(java.sql.Connection connection, UUID uuid, PendingTransfer transfer) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(upsertTransferSql())) {
            statement.setString(1, uuid.toString());
            statement.setString(2, transfer.world());
            statement.setDouble(3, transfer.x());
            statement.setDouble(4, transfer.y());
            statement.setDouble(5, transfer.z());
            statement.setFloat(6, transfer.yaw());
            statement.setFloat(7, transfer.pitch());
            statement.setString(8, transfer.direction().name());
            statement.setLong(9, System.currentTimeMillis());
            statement.executeUpdate();
        }
    }

    public record ServerState(String serverId, String displayName, long lastSeenMillis, String pluginVersion) {
        public boolean isAlive(long thresholdMillis) {
            return System.currentTimeMillis() - lastSeenMillis <= thresholdMillis;
        }
    }

    public record PendingTransfer(String world, double x, double y, double z, float yaw, float pitch, BorderDirection direction) {
    }

    public record LimboReturn(UUID uuid, String originServer, String world, double x, double y, double z,
                              float yaw, float pitch) {
    }

    public void saveLimboReturnSync(UUID uuid, String originServer, String world,
                                    double x, double y, double z, float yaw, float pitch) {
        try {
            jdbc.run(connection -> {
                try (PreparedStatement statement = connection.prepareStatement(jdbc.isMysql() ? """
                        INSERT INTO rarutils_limbo_return (uuid, origin_server, world, x, y, z, yaw, pitch, queued_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE
                            origin_server = VALUES(origin_server),
                            world = VALUES(world),
                            x = VALUES(x),
                            y = VALUES(y),
                            z = VALUES(z),
                            yaw = VALUES(yaw),
                            pitch = VALUES(pitch),
                            queued_at = VALUES(queued_at)
                        """ : """
                        INSERT INTO rarutils_limbo_return (uuid, origin_server, world, x, y, z, yaw, pitch, queued_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET
                            origin_server = excluded.origin_server,
                            world = excluded.world,
                            x = excluded.x,
                            y = excluded.y,
                            z = excluded.z,
                            yaw = excluded.yaw,
                            pitch = excluded.pitch,
                            queued_at = excluded.queued_at
                        """)) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, originServer);
                    statement.setString(3, world);
                    statement.setDouble(4, x);
                    statement.setDouble(5, y);
                    statement.setDouble(6, z);
                    statement.setFloat(7, yaw);
                    statement.setFloat(8, pitch);
                    statement.setLong(9, System.currentTimeMillis());
                    statement.executeUpdate();
                }
            });
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save limbo return", ex);
        }
    }

    public CompletableFuture<Optional<LimboReturn>> takeLimboReturn(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement select = connection.prepareStatement(
                            "SELECT origin_server, world, x, y, z, yaw, pitch FROM rarutils_limbo_return WHERE uuid = ?")) {
                        select.setString(1, uuid.toString());
                        try (ResultSet result = select.executeQuery()) {
                            if (!result.next()) {
                                return Optional.<LimboReturn>empty();
                            }
                            LimboReturn record = new LimboReturn(
                                    uuid,
                                    result.getString("origin_server"),
                                    result.getString("world"),
                                    result.getDouble("x"),
                                    result.getDouble("y"),
                                    result.getDouble("z"),
                                    result.getFloat("yaw"),
                                    result.getFloat("pitch"));
                            try (PreparedStatement delete = connection.prepareStatement(
                                    "DELETE FROM rarutils_limbo_return WHERE uuid = ?")) {
                                delete.setString(1, uuid.toString());
                                delete.executeUpdate();
                            }
                            return Optional.of(record);
                        }
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to read limbo return", ex);
                return Optional.empty();
            }
        });
    }

    public CompletableFuture<Optional<LimboReturn>> findLimboReturn(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement select = connection.prepareStatement(
                            "SELECT origin_server, world, x, y, z, yaw, pitch FROM rarutils_limbo_return WHERE uuid = ?")) {
                        select.setString(1, uuid.toString());
                        try (ResultSet result = select.executeQuery()) {
                            if (!result.next()) {
                                return Optional.<LimboReturn>empty();
                            }
                            return Optional.of(new LimboReturn(
                                    uuid,
                                    result.getString("origin_server"),
                                    result.getString("world"),
                                    result.getDouble("x"),
                                    result.getDouble("y"),
                                    result.getDouble("z"),
                                    result.getFloat("yaw"),
                                    result.getFloat("pitch")));
                        }
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to find limbo return", ex);
                return Optional.empty();
            }
        });
    }

    public CompletableFuture<List<LimboReturn>> listLimboReturnsForOrigin(String originServer) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    List<LimboReturn> rows = new ArrayList<>();
                    try (PreparedStatement select = connection.prepareStatement(
                            "SELECT uuid, origin_server, world, x, y, z, yaw, pitch FROM rarutils_limbo_return WHERE origin_server = ?")) {
                        select.setString(1, originServer);
                        try (ResultSet result = select.executeQuery()) {
                            while (result.next()) {
                                rows.add(new LimboReturn(
                                        UUID.fromString(result.getString("uuid")),
                                        result.getString("origin_server"),
                                        result.getString("world"),
                                        result.getDouble("x"),
                                        result.getDouble("y"),
                                        result.getDouble("z"),
                                        result.getFloat("yaw"),
                                        result.getFloat("pitch")));
                            }
                        }
                    }
                    return rows;
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to list limbo returns", ex);
                return List.of();
            }
        });
    }
}
