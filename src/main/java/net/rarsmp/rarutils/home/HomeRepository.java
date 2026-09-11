package net.rarsmp.rarutils.home;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class HomeRepository {

    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_homes (
                uuid TEXT NOT NULL,
                name TEXT NOT NULL,
                world TEXT NOT NULL,
                x REAL NOT NULL,
                y REAL NOT NULL,
                z REAL NOT NULL,
                yaw REAL NOT NULL,
                pitch REAL NOT NULL,
                PRIMARY KEY (uuid, name)
            )
            """;
    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_homes (
                uuid VARCHAR(36) NOT NULL,
                name VARCHAR(64) NOT NULL,
                world VARCHAR(255) NOT NULL,
                x DOUBLE NOT NULL,
                y DOUBLE NOT NULL,
                z DOUBLE NOT NULL,
                yaw DOUBLE NOT NULL,
                pitch DOUBLE NOT NULL,
                PRIMARY KEY (uuid, name)
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final JdbcConnections jdbc;

    public HomeRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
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

    public CompletableFuture<List<Home>> loadForPlayer(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    List<Home> homes = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT * FROM rarutils_homes WHERE uuid = ? ORDER BY name")) {
                        statement.setString(1, uuid.toString());
                        try (ResultSet result = statement.executeQuery()) {
                            while (result.next()) {
                                homes.add(read(result));
                            }
                        }
                    }
                    return homes;
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load homes for " + uuid, ex);
                return List.of();
            }
        });
    }

    public CompletableFuture<Void> saveHome(Home home) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                jdbc.run(connection -> {
                    String sql = jdbc.isMysql() ? """
                            INSERT INTO rarutils_homes(uuid, name, world, x, y, z, yaw, pitch)
                            VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                            ON DUPLICATE KEY UPDATE
                                world=VALUES(world),
                                x=VALUES(x),
                                y=VALUES(y),
                                z=VALUES(z),
                                yaw=VALUES(yaw),
                                pitch=VALUES(pitch)
                            """ : """
                            INSERT INTO rarutils_homes(uuid, name, world, x, y, z, yaw, pitch)
                            VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                            ON CONFLICT(uuid, name) DO UPDATE SET
                                world=excluded.world,
                                x=excluded.x,
                                y=excluded.y,
                                z=excluded.z,
                                yaw=excluded.yaw,
                                pitch=excluded.pitch
                            """;
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        bind(statement, home);
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save home " + home.getName(), ex);
            }
            return null;
        });
    }

    public CompletableFuture<Void> deleteHome(UUID uuid, String name) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM rarutils_homes WHERE uuid = ? AND name = ?")) {
                        statement.setString(1, uuid.toString());
                        statement.setString(2, name);
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to delete home " + name, ex);
            }
            return null;
        });
    }

    public CompletableFuture<Void> renameHome(UUID uuid, String oldName, String newName) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE rarutils_homes SET name = ? WHERE uuid = ? AND name = ?")) {
                        statement.setString(1, newName);
                        statement.setString(2, uuid.toString());
                        statement.setString(3, oldName);
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to rename home " + oldName, ex);
            }
            return null;
        });
    }

    private static Home read(ResultSet result) throws Exception {
        return new Home(
                UUID.fromString(result.getString("uuid")),
                result.getString("name"),
                result.getString("world"),
                result.getDouble("x"),
                result.getDouble("y"),
                result.getDouble("z"),
                result.getFloat("yaw"),
                result.getFloat("pitch")
        );
    }

    private static void bind(PreparedStatement statement, Home home) throws Exception {
        statement.setString(1, home.getOwnerId().toString());
        statement.setString(2, home.getName());
        statement.setString(3, home.getWorldName());
        statement.setDouble(4, home.getX());
        statement.setDouble(5, home.getY());
        statement.setDouble(6, home.getZ());
        statement.setFloat(7, home.getYaw());
        statement.setFloat(8, home.getPitch());
    }
}
