package net.rarsmp.rarutils.goliath;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class ApiTokenRepository {

    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_api_tokens (
                token TEXT PRIMARY KEY,
                player_uuid TEXT NOT NULL,
                player_name TEXT NOT NULL,
                color_hex TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """;
    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_api_tokens (
                token VARCHAR(64) PRIMARY KEY,
                player_uuid VARCHAR(36) NOT NULL,
                player_name VARCHAR(32) NOT NULL,
                color_hex VARCHAR(8) NOT NULL,
                created_at BIGINT NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final JdbcConnections jdbc;

    public ApiTokenRepository(RarUtils plugin) {
        this.plugin = plugin;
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

    public void save(ApiToken token) throws Exception {
        String sql = jdbc.isMysql()
                ? """
                INSERT INTO rarutils_api_tokens (token, player_uuid, player_name, color_hex, created_at)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE player_name = VALUES(player_name), color_hex = VALUES(color_hex)
                """
                : """
                INSERT OR REPLACE INTO rarutils_api_tokens (token, player_uuid, player_name, color_hex, created_at)
                VALUES (?, ?, ?, ?, ?)
                """;
        jdbc.run(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, token.token());
                statement.setString(2, token.playerUuid().toString());
                statement.setString(3, token.playerName());
                statement.setString(4, token.colorHex());
                statement.setLong(5, token.createdAt());
                statement.executeUpdate();
            }
        });
    }

    public Optional<ApiToken> find(String token) throws Exception {
        return jdbc.query(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT token, player_uuid, player_name, color_hex, created_at FROM rarutils_api_tokens WHERE token = ?")) {
                statement.setString(1, token);
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(readToken(rs));
                }
            }
        });
    }

    public Optional<ApiToken> findByPlayerUuid(UUID playerUuid) throws Exception {
        return jdbc.query(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    """
                    SELECT token, player_uuid, player_name, color_hex, created_at
                    FROM rarutils_api_tokens
                    WHERE player_uuid = ?
                    ORDER BY created_at DESC
                    LIMIT 1
                    """)) {
                statement.setString(1, playerUuid.toString());
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(readToken(rs));
                }
            }
        });
    }

    public Map<UUID, ApiToken> loadAllByPlayer() throws Exception {
        return jdbc.query(connection -> {
            Map<UUID, ApiToken> tokens = new HashMap<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    """
                    SELECT token, player_uuid, player_name, color_hex, created_at
                    FROM rarutils_api_tokens
                    ORDER BY created_at DESC
                    """)) {
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        ApiToken token = readToken(rs);
                        tokens.putIfAbsent(token.playerUuid(), token);
                    }
                }
            }
            return tokens;
        });
    }

    public boolean deleteByPlayerUuid(UUID playerUuid) throws Exception {
        return jdbc.query(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM rarutils_api_tokens WHERE player_uuid = ?")) {
                statement.setString(1, playerUuid.toString());
                return statement.executeUpdate() > 0;
            }
        });
    }

    private static ApiToken readToken(ResultSet rs) throws Exception {
        return new ApiToken(
                rs.getString("token"),
                UUID.fromString(rs.getString("player_uuid")),
                rs.getString("player_name"),
                rs.getString("color_hex"),
                rs.getLong("created_at"));
    }
}
