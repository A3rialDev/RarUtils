package net.rarsmp.rarutils.goliath;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.storage.JdbcConnections;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public final class DuelReplayRepository {

    private static final String CREATE_SQLITE = """
            CREATE TABLE IF NOT EXISTS rarutils_duel_replays (
                id TEXT PRIMARY KEY,
                winner_uuid TEXT NOT NULL,
                winner_name TEXT NOT NULL,
                loser_uuid TEXT NOT NULL,
                loser_name TEXT NOT NULL,
                wager REAL NOT NULL,
                finished_at INTEGER NOT NULL,
                forfeit INTEGER NOT NULL
            )
            """;
    private static final String CREATE_MYSQL = """
            CREATE TABLE IF NOT EXISTS rarutils_duel_replays (
                id VARCHAR(16) PRIMARY KEY,
                winner_uuid VARCHAR(36) NOT NULL,
                winner_name VARCHAR(32) NOT NULL,
                loser_uuid VARCHAR(36) NOT NULL,
                loser_name VARCHAR(32) NOT NULL,
                wager DOUBLE NOT NULL,
                finished_at BIGINT NOT NULL,
                forfeit TINYINT(1) NOT NULL
            )
            """;

    private final RarUtils plugin;
    private final JdbcConnections jdbc;
    private final AtomicInteger counter = new AtomicInteger(1);

    public DuelReplayRepository(RarUtils plugin) {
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
        loadCounter();
    }

    private void loadCounter() throws Exception {
        jdbc.run(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id FROM rarutils_duel_replays ORDER BY id DESC LIMIT 1");
                 ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    bumpCounter(rs.getString("id"));
                }
            }
        });
    }

    private void bumpCounter(String id) {
        if (id == null || !id.startsWith("R-")) {
            return;
        }
        try {
            int num = Integer.parseInt(id.substring(2));
            counter.updateAndGet(current -> Math.max(current, num + 1));
        } catch (NumberFormatException ignored) {
        }
    }

    public String nextId() {
        return String.format("R-%04d", counter.getAndIncrement());
    }

    public void save(DuelReplay replay) throws Exception {
        String sql = jdbc.isMysql()
                ? """
                INSERT INTO rarutils_duel_replays
                (id, winner_uuid, winner_name, loser_uuid, loser_name, wager, finished_at, forfeit)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE winner_name = VALUES(winner_name), loser_name = VALUES(loser_name)
                """
                : """
                INSERT OR REPLACE INTO rarutils_duel_replays
                (id, winner_uuid, winner_name, loser_uuid, loser_name, wager, finished_at, forfeit)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        jdbc.run(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, replay.id());
                statement.setString(2, replay.winnerUuid().toString());
                statement.setString(3, replay.winnerName());
                statement.setString(4, replay.loserUuid().toString());
                statement.setString(5, replay.loserName());
                statement.setDouble(6, replay.wager());
                statement.setLong(7, replay.finishedAt());
                statement.setInt(8, replay.forfeit() ? 1 : 0);
                statement.executeUpdate();
            }
        });
    }

    public Optional<DuelReplay> find(String id) throws Exception {
        return jdbc.query(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT * FROM rarutils_duel_replays WHERE id = ?")) {
                statement.setString(1, id);
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(map(rs));
                }
            }
        });
    }

    private static DuelReplay map(ResultSet rs) throws Exception {
        return new DuelReplay(
                rs.getString("id"),
                UUID.fromString(rs.getString("winner_uuid")),
                rs.getString("winner_name"),
                UUID.fromString(rs.getString("loser_uuid")),
                rs.getString("loser_name"),
                rs.getDouble("wager"),
                rs.getLong("finished_at"),
                rs.getInt("forfeit") == 1
        );
    }

    /** Fallback when JDBC tables are unavailable. */
    public void saveYaml(DuelReplay replay) {
        YamlConfiguration yaml = plugin.getYamlBlobStore().loadYaml("duel-replays", "data/duel-replays.yml");
        String path = "replays." + replay.id();
        yaml.set(path + ".winner-uuid", replay.winnerUuid().toString());
        yaml.set(path + ".winner-name", replay.winnerName());
        yaml.set(path + ".loser-uuid", replay.loserUuid().toString());
        yaml.set(path + ".loser-name", replay.loserName());
        yaml.set(path + ".wager", replay.wager());
        yaml.set(path + ".finished-at", replay.finishedAt());
        yaml.set(path + ".forfeit", replay.forfeit());
        plugin.getYamlBlobStore().saveYamlSync("duel-replays", yaml);
        bumpCounter(replay.id());
    }

    public Optional<DuelReplay> findYaml(String id) {
        YamlConfiguration yaml = plugin.getYamlBlobStore().loadYaml("duel-replays", "data/duel-replays.yml");
        ConfigurationSection section = yaml.getConfigurationSection("replays." + id);
        if (section == null) {
            return Optional.empty();
        }
        return Optional.of(new DuelReplay(
                id,
                UUID.fromString(section.getString("winner-uuid")),
                section.getString("winner-name", "Unknown"),
                UUID.fromString(section.getString("loser-uuid")),
                section.getString("loser-name", "Unknown"),
                section.getDouble("wager"),
                section.getLong("finished-at"),
                section.getBoolean("forfeit")
        ));
    }
}
