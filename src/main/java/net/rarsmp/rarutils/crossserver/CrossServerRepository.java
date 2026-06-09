package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.AsyncExecutor;
import org.bukkit.Bukkit;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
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

    private static final String CREATE_REGISTRY = """
            CREATE TABLE IF NOT EXISTS rarutils_server_registry (
                server_id TEXT PRIMARY KEY,
                display_name TEXT,
                last_seen INTEGER NOT NULL,
                plugin_version TEXT
            )
            """;
    private static final String CREATE_TRANSFER = """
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

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final File databaseFile;
    private Connection connection;

    public CrossServerRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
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
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(CREATE_REGISTRY);
            statement.executeUpdate(CREATE_TRANSFER);
        }
    }

    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to close cross-server SQLite connection", ex);
            }
            connection = null;
        }
    }

    public boolean isConnected() {
        try {
            return connection != null && !connection.isClosed();
        } catch (Exception ex) {
            return false;
        }
    }

    public void heartbeat(String serverId, String displayName) {
        asyncExecutor.runAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement("""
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
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to write server heartbeat", ex);
            }
        });
    }

    public CompletableFuture<List<ServerState>> listServers() {
        return asyncExecutor.supplyAsync(() -> {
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
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to list server registry", ex);
            }
            return states;
        });
    }

    public void savePendingTransfer(UUID uuid, PendingTransfer transfer) {
        asyncExecutor.runAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement("""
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
                    """)) {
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
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save pending transfer", ex);
            }
        });
    }

    public void savePendingTransferSync(UUID uuid, PendingTransfer transfer) {
        try (PreparedStatement statement = connection.prepareStatement("""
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
                """)) {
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
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save pending transfer", ex);
        }
    }

    public boolean hasPendingTransferSync(UUID uuid) {
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT 1 FROM rarutils_pending_transfer WHERE uuid = ? LIMIT 1")) {
            select.setString(1, uuid.toString());
            try (ResultSet result = select.executeQuery()) {
                return result.next();
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to check pending transfer", ex);
            return false;
        }
    }

    public CompletableFuture<Optional<PendingTransfer>> takePendingTransfer(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try (PreparedStatement select = connection.prepareStatement(
                    "SELECT world, x, y, z, yaw, pitch, direction FROM rarutils_pending_transfer WHERE uuid = ?")) {
                select.setString(1, uuid.toString());
                try (ResultSet result = select.executeQuery()) {
                    if (!result.next()) {
                        return Optional.empty();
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
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to read pending transfer", ex);
                return Optional.empty();
            }
        });
    }

    public record ServerState(String serverId, String displayName, long lastSeenMillis, String pluginVersion) {
        public boolean isAlive(long thresholdMillis) {
            return System.currentTimeMillis() - lastSeenMillis <= thresholdMillis;
        }
    }

    public record PendingTransfer(String world, double x, double y, double z, float yaw, float pitch, BorderDirection direction) {
    }
}
