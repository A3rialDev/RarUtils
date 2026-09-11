package net.rarsmp.rarutils.warp;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class WarpRepository {

    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_warps (
                name TEXT PRIMARY KEY,
                server TEXT NOT NULL,
                world TEXT NOT NULL,
                x REAL NOT NULL,
                y REAL NOT NULL,
                z REAL NOT NULL,
                yaw REAL NOT NULL,
                pitch REAL NOT NULL
            )
            """;
    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_warps (
                name VARCHAR(64) PRIMARY KEY,
                server VARCHAR(64) NOT NULL,
                world VARCHAR(255) NOT NULL,
                x DOUBLE NOT NULL,
                y DOUBLE NOT NULL,
                z DOUBLE NOT NULL,
                yaw DOUBLE NOT NULL,
                pitch DOUBLE NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final JdbcConnections jdbc;

    public WarpRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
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

    public CompletableFuture<Collection<Warp>> loadAll() {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    List<Warp> warps = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM rarutils_warps");
                         ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            warps.add(read(result));
                        }
                    }
                    return warps;
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load warps", ex);
                return List.of();
            }
        });
    }

    public CompletableFuture<Void> saveWarp(Warp warp) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                jdbc.run(connection -> {
                    String sql = jdbc.isMysql() ? """
                            INSERT INTO rarutils_warps(name, server, world, x, y, z, yaw, pitch)
                            VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                            ON DUPLICATE KEY UPDATE
                                server=VALUES(server),
                                world=VALUES(world),
                                x=VALUES(x),
                                y=VALUES(y),
                                z=VALUES(z),
                                yaw=VALUES(yaw),
                                pitch=VALUES(pitch)
                            """ : """
                            INSERT INTO rarutils_warps(name, server, world, x, y, z, yaw, pitch)
                            VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                            ON CONFLICT(name) DO UPDATE SET
                                server=excluded.server,
                                world=excluded.world,
                                x=excluded.x,
                                y=excluded.y,
                                z=excluded.z,
                                yaw=excluded.yaw,
                                pitch=excluded.pitch
                            """;
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        bind(statement, warp);
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save warp " + warp.getName(), ex);
            }
            return null;
        });
    }

    public CompletableFuture<Void> deleteWarp(String name) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM rarutils_warps WHERE name = ?")) {
                        statement.setString(1, name.toLowerCase());
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to delete warp " + name, ex);
            }
            return null;
        });
    }

    private static Warp read(ResultSet result) throws Exception {
        return new Warp(
                result.getString("name"),
                result.getString("server"),
                result.getString("world"),
                result.getDouble("x"),
                result.getDouble("y"),
                result.getDouble("z"),
                result.getFloat("yaw"),
                result.getFloat("pitch")
        );
    }

    private static void bind(PreparedStatement statement, Warp warp) throws Exception {
        statement.setString(1, warp.getName());
        statement.setString(2, warp.getServer());
        statement.setString(3, warp.getWorldName());
        statement.setDouble(4, warp.getX());
        statement.setDouble(5, warp.getY());
        statement.setDouble(6, warp.getZ());
        statement.setFloat(7, warp.getYaw());
        statement.setFloat(8, warp.getPitch());
    }
}
