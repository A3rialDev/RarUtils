package net.rarsmp.rarutils.social;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import net.rarsmp.rarutils.util.AsyncExecutor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class PlayerPresenceRepository {

    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_player_presence (
                uuid TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                server TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """;
    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_player_presence (
                uuid VARCHAR(36) PRIMARY KEY,
                name VARCHAR(64) NOT NULL,
                server VARCHAR(64) NOT NULL,
                updated_at BIGINT NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final JdbcConnections jdbc;

    public PlayerPresenceRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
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

    public void upsert(UUID uuid, String name, String server) {
        asyncExecutor.runAsync(() -> {
            try {
                jdbc.run(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(jdbc.isMysql() ? """
                            INSERT INTO rarutils_player_presence (uuid, name, server, updated_at)
                            VALUES (?, ?, ?, ?)
                            ON DUPLICATE KEY UPDATE
                                name = VALUES(name),
                                server = VALUES(server),
                                updated_at = VALUES(updated_at)
                            """ : """
                            INSERT INTO rarutils_player_presence (uuid, name, server, updated_at)
                            VALUES (?, ?, ?, ?)
                            ON CONFLICT(uuid) DO UPDATE SET
                                name = excluded.name,
                                server = excluded.server,
                                updated_at = excluded.updated_at
                            """)) {
                        statement.setString(1, uuid.toString());
                        statement.setString(2, name);
                        statement.setString(3, server);
                        statement.setLong(4, System.currentTimeMillis());
                        statement.executeUpdate();
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to upsert player presence for " + uuid, ex);
            }
        });
    }

    public CompletableFuture<Optional<PresenceRecord>> findByName(String name) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT uuid, name, server, updated_at FROM rarutils_player_presence WHERE LOWER(name) = LOWER(?) ORDER BY updated_at DESC LIMIT 1")) {
                        statement.setString(1, name);
                        try (ResultSet result = statement.executeQuery()) {
                            if (result.next()) {
                                return Optional.of(new PresenceRecord(
                                        UUID.fromString(result.getString("uuid")),
                                        result.getString("name"),
                                        result.getString("server"),
                                        result.getLong("updated_at")));
                            }
                        }
                    }
                    return Optional.<PresenceRecord>empty();
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to lookup presence for " + name, ex);
                return Optional.empty();
            }
        });
    }

    public CompletableFuture<Optional<PresenceRecord>> findByUuid(UUID uuid) {
        return asyncExecutor.supplyAsync(() -> {
            try {
                return jdbc.query(connection -> {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT uuid, name, server, updated_at FROM rarutils_player_presence WHERE uuid = ?")) {
                        statement.setString(1, uuid.toString());
                        try (ResultSet result = statement.executeQuery()) {
                            if (result.next()) {
                                return Optional.of(read(result));
                            }
                        }
                    }
                    return Optional.<PresenceRecord>empty();
                });
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to lookup presence for " + uuid, ex);
                return Optional.empty();
            }
        });
    }

    private PresenceRecord read(ResultSet result) throws Exception {
        return new PresenceRecord(
                UUID.fromString(result.getString("uuid")),
                result.getString("name"),
                result.getString("server"),
                result.getLong("updated_at"));
    }

    public record PresenceRecord(UUID uuid, String name, String server, long updatedAtMillis) {
        public boolean isOnlineOn(String serverName) {
            return server.equalsIgnoreCase(serverName);
        }
    }

    public Optional<PresenceRecord> findLocalOnline(String name, String serverName) {
        var online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(new PresenceRecord(online.getUniqueId(), online.getName(), serverName, System.currentTimeMillis()));
        }
        for (var player : Bukkit.getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(name)) {
                return Optional.of(new PresenceRecord(player.getUniqueId(), player.getName(), serverName, System.currentTimeMillis()));
            }
        }
        return Optional.empty();
    }

    public Optional<PresenceRecord> findLocalOnline(UUID uuid, String serverName) {
        var online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return Optional.of(new PresenceRecord(uuid, online.getName(), serverName, System.currentTimeMillis()));
        }
        return Optional.empty();
    }

    public OfflinePlayer resolveOffline(String name) {
        OfflinePlayer exact = Bukkit.getOfflinePlayer(name);
        if (exact.hasPlayedBefore() || exact.isOnline()) {
            return exact;
        }
        return null;
    }
}
