package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.AsyncExecutor;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class CrossRegionChatRepository {

    private static final String CREATE = """
            CREATE TABLE IF NOT EXISTS rarutils_cross_chat (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                region TEXT NOT NULL,
                server_id TEXT NOT NULL,
                sender_uuid TEXT NOT NULL,
                sender_name TEXT NOT NULL,
                message TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final AsyncExecutor asyncExecutor;
    private final File databaseFile;
    private Connection connection;

    public CrossRegionChatRepository(RarUtils plugin, AsyncExecutor asyncExecutor) {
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
            statement.executeUpdate(CREATE);
        }
    }

    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to close cross-region chat SQLite connection", ex);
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

    public void insert(String region, String serverId, UUID senderUuid, String senderName, String message) {
        asyncExecutor.runAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO rarutils_cross_chat (region, server_id, sender_uuid, sender_name, message, created_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """)) {
                statement.setString(1, region);
                statement.setString(2, serverId);
                statement.setString(3, senderUuid.toString());
                statement.setString(4, senderName);
                statement.setString(5, message);
                statement.setLong(6, System.currentTimeMillis());
                statement.executeUpdate();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to insert cross-region chat message", ex);
            }
        });
    }

    public CompletableFuture<List<ChatMessage>> fetchAfter(long afterId, String excludeServerId) {
        return asyncExecutor.supplyAsync(() -> {
            List<ChatMessage> messages = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT id, region, server_id, sender_uuid, sender_name, message, created_at
                    FROM rarutils_cross_chat
                    WHERE id > ? AND server_id <> ?
                    ORDER BY id ASC
                    LIMIT 100
                    """)) {
                statement.setLong(1, afterId);
                statement.setString(2, excludeServerId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        messages.add(new ChatMessage(
                                result.getLong("id"),
                                result.getString("region"),
                                result.getString("server_id"),
                                UUID.fromString(result.getString("sender_uuid")),
                                result.getString("sender_name"),
                                result.getString("message"),
                                result.getLong("created_at")));
                    }
                }
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to fetch cross-region chat messages", ex);
            }
            return messages;
        });
    }

    public CompletableFuture<Long> maxId() {
        return asyncExecutor.supplyAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COALESCE(MAX(id), 0) FROM rarutils_cross_chat");
                 ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getLong(1);
                }
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to read cross-region chat max id", ex);
            }
            return 0L;
        });
    }

    public void cleanupOld(long olderThanMillis) {
        asyncExecutor.runAsync(() -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM rarutils_cross_chat WHERE created_at < ?")) {
                statement.setLong(1, olderThanMillis);
                statement.executeUpdate();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to clean cross-region chat messages", ex);
            }
        });
    }

    public record ChatMessage(
            long id,
            String region,
            String serverId,
            UUID senderUuid,
            String senderName,
            String message,
            long createdAtMillis
    ) {
    }
}
