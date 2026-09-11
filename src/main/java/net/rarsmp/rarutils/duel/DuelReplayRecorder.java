package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelReplayRecorder {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHANUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private final RarUtils plugin;
    private final Map<UUID, ActiveRecording> active = new ConcurrentHashMap<>();

    public DuelReplayRecorder(RarUtils plugin) {
        this.plugin = plugin;
    }

    public String start(Player one, Player two, String arenaName) {
        String id = generateId();
        ActiveRecording recording = new ActiveRecording(
                id,
                one.getUniqueId(),
                one.getName(),
                two.getUniqueId(),
                two.getName(),
                arenaName,
                one.getWorld().getName(),
                new ArrayList<>(),
                0
        );
        active.put(one.getUniqueId(), recording);
        active.put(two.getUniqueId(), recording);
        recording.frames().add(DuelReplayFrame.capture(0, one, two, "start"));
        return id;
    }

    public void tick(Player one, Player two) {
        ActiveRecording recording = active.get(one.getUniqueId());
        if (recording == null) {
            return;
        }
        recording.frames().add(DuelReplayFrame.capture(recording.frames().size(), one, two, ""));
    }

    public Optional<StoredReplay> finish(UUID playerId, String resultEvent) {
        ActiveRecording recording = active.remove(playerId);
        if (recording == null) {
            return Optional.empty();
        }
        active.values().removeIf(r -> r.id().equals(recording.id()));
        Player one = Bukkit.getPlayer(recording.playerOne());
        Player two = Bukkit.getPlayer(recording.playerTwo());
        if (one != null && two != null) {
            recording.frames().add(DuelReplayFrame.capture(recording.frames().size(), one, two, resultEvent));
        }
        StoredReplay stored = StoredReplay.fromRecording(recording);
        save(stored);
        return Optional.of(stored);
    }

    public Optional<StoredReplay> load(String id) {
        String normalized = normalizeId(id);
        File file = new File(plugin.getDataFolder(), "data/duel-replays/" + normalized + ".yml");
        if (!file.exists()) {
            return Optional.empty();
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        return Optional.of(StoredReplay.fromYaml(yaml));
    }

    private void save(StoredReplay replay) {
        File dir = new File(plugin.getDataFolder(), "data/duel-replays");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File file = new File(dir, replay.id() + ".yml");
        try {
            replay.toYaml().save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save duel replay " + replay.id() + ": " + ex.getMessage());
        }
    }

    public static String generateId() {
        StringBuilder builder = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            builder.append(ALPHANUM.charAt(RANDOM.nextInt(ALPHANUM.length())));
        }
        return builder.toString();
    }

    public static String normalizeId(String id) {
        if (id == null) {
            return "";
        }
        String trimmed = id.trim();
        if (trimmed.toUpperCase(Locale.ROOT).startsWith("R-")) {
            return trimmed.substring(2);
        }
        return trimmed;
    }

    public record ActiveRecording(
            String id,
            UUID playerOne,
            String playerOneName,
            UUID playerTwo,
            String playerTwoName,
            String arenaName,
            String worldName,
            List<DuelReplayFrame> frames,
            int tick
    ) {
    }

    public record StoredReplay(
            String id,
            UUID playerOne,
            String playerOneName,
            UUID playerTwo,
            String playerTwoName,
            String arenaName,
            String worldName,
            long finishedAt,
            List<DuelReplayFrame> frames
    ) {
        static StoredReplay fromYaml(YamlConfiguration yaml) {
            List<DuelReplayFrame> frames = new ArrayList<>();
            List<Map<?, ?>> raw = yaml.getMapList("frames");
            for (Map<?, ?> map : raw) {
                frames.add(frameFromMap(map));
            }
            return new StoredReplay(
                    yaml.getString("id", ""),
                    UUID.fromString(yaml.getString("player-one.uuid")),
                    yaml.getString("player-one.name", "Player"),
                    UUID.fromString(yaml.getString("player-two.uuid")),
                    yaml.getString("player-two.name", "Player"),
                    yaml.getString("arena", ""),
                    yaml.getString("world", "world"),
                    yaml.getLong("finished-at", System.currentTimeMillis()),
                    frames
            );
        }

        YamlConfiguration toYaml() {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("id", id);
            yaml.set("arena", arenaName);
            yaml.set("world", worldName);
            yaml.set("finished-at", finishedAt);
            yaml.set("player-one.uuid", playerOne.toString());
            yaml.set("player-one.name", playerOneName);
            yaml.set("player-two.uuid", playerTwo.toString());
            yaml.set("player-two.name", playerTwoName);
            List<Map<String, Object>> serialized = new ArrayList<>();
            for (DuelReplayFrame frame : frames) {
                serialized.add(frameToMap(frame));
            }
            yaml.set("frames", serialized);
            return yaml;
        }

        private static Map<String, Object> frameToMap(DuelReplayFrame frame) {
            return Map.ofEntries(
                    Map.entry("tick", frame.tick()),
                    Map.entry("p1x", frame.p1x()), Map.entry("p1y", frame.p1y()), Map.entry("p1z", frame.p1z()),
                    Map.entry("p1yaw", frame.p1yaw()), Map.entry("p1pitch", frame.p1pitch()),
                    Map.entry("p2x", frame.p2x()), Map.entry("p2y", frame.p2y()), Map.entry("p2z", frame.p2z()),
                    Map.entry("p2yaw", frame.p2yaw()), Map.entry("p2pitch", frame.p2pitch()),
                    Map.entry("p1Health", frame.p1Health()), Map.entry("p2Health", frame.p2Health()),
                    Map.entry("p1Equipment", frame.p1Equipment()), Map.entry("p2Equipment", frame.p2Equipment()),
                    Map.entry("event", frame.event())
            );
        }

        @SuppressWarnings("unchecked")
        private static DuelReplayFrame frameFromMap(Map<?, ?> map) {
            Object tickObj = map.get("tick");
            int tick = tickObj instanceof Number number ? number.intValue() : 0;
            Object p1Equip = map.get("p1Equipment");
            Object p2Equip = map.get("p2Equipment");
            Object eventObj = map.get("event");
            List<String> p1Equipment = p1Equip instanceof List<?> list
                    ? (List<String>) list
                    : List.of();
            List<String> p2Equipment = p2Equip instanceof List<?> list
                    ? (List<String>) list
                    : List.of();
            String event = eventObj != null ? String.valueOf(eventObj) : "";
            return new DuelReplayFrame(
                    tick,
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    toDouble(map.get("p1x")), toDouble(map.get("p1y")), toDouble(map.get("p1z")),
                    toFloat(map.get("p1yaw")), toFloat(map.get("p1pitch")),
                    toDouble(map.get("p2x")), toDouble(map.get("p2y")), toDouble(map.get("p2z")),
                    toFloat(map.get("p2yaw")), toFloat(map.get("p2pitch")),
                    toDouble(map.get("p1Health")), toDouble(map.get("p2Health")),
                    p1Equipment,
                    p2Equipment,
                    event
            );
        }

        private static double toDouble(Object value) {
            return value instanceof Number number ? number.doubleValue() : 0.0;
        }

        private static float toFloat(Object value) {
            return value instanceof Number number ? number.floatValue() : 0.0f;
        }

        static StoredReplay fromRecording(ActiveRecording recording) {
            return new StoredReplay(
                    recording.id(),
                    recording.playerOne(),
                    recording.playerOneName(),
                    recording.playerTwo(),
                    recording.playerTwoName(),
                    recording.arenaName(),
                    recording.worldName(),
                    System.currentTimeMillis(),
                    new ArrayList<>(recording.frames())
            );
        }
    }

    public Location frameLocation(StoredReplay replay, DuelReplayFrame frame, boolean playerOne) {
        World world = Bukkit.getWorld(replay.worldName());
        if (world == null) {
            return null;
        }
        if (playerOne) {
            return new Location(world, frame.p1x(), frame.p1y(), frame.p1z(), frame.p1yaw(), frame.p1pitch());
        }
        return new Location(world, frame.p2x(), frame.p2y(), frame.p2z(), frame.p2yaw(), frame.p2pitch());
    }
}
