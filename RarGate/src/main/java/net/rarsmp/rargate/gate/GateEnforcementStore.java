package net.rarsmp.rargate.gate;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class GateEnforcementStore {

    record ActiveBan(String name, String id, String detection, String reason, long expiresAt, int offenseCount) {
        boolean isActive() {
            return expiresAt < 0 || expiresAt > System.currentTimeMillis();
        }
    }

    private static final char[] ID_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final int ID_LENGTH = 7;

    private String nextBanId() {
        String id;
        do {
            char[] code = new char[ID_LENGTH];
            for (int i = 0; i < ID_LENGTH; i++) {
                code[i] = ID_CHARS[java.util.concurrent.ThreadLocalRandom.current().nextInt(ID_CHARS.length)];
            }
            id = "#" + new String(code);
        } while (findBanById(id).isPresent());
        return id;
    }

    private Optional<UUID> findBanById(String id) {
        for (Map.Entry<UUID, ActiveBan> entry : bans.entrySet()) {
            if (entry.getValue().id() != null && entry.getValue().id().equalsIgnoreCase(id)) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    /** Finds a banned player's UUID by exact-or-case-insensitive name, or by ban id (with or without '#'). */
    Optional<UUID> findBan(String query) {
        if (query == null || query.isBlank()) {
            return Optional.empty();
        }
        String q = query.trim();
        String asId = q.startsWith("#") ? q : "#" + q;
        for (Map.Entry<UUID, ActiveBan> entry : bans.entrySet()) {
            ActiveBan ban = entry.getValue();
            if ((ban.name() != null && ban.name().equalsIgnoreCase(q))
                    || (ban.id() != null && ban.id().equalsIgnoreCase(asId))) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    private final Path warningsPath;
    private final Path bansPath;
    private final Yaml yaml;
    private final Map<UUID, Long> warnings = new ConcurrentHashMap<>();
    private final Map<UUID, ActiveBan> bans = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> banCounts = new ConcurrentHashMap<>();

    GateEnforcementStore(Path dataDirectory) {
        this.warningsPath = dataDirectory.resolve("warnings.yml");
        this.bansPath = dataDirectory.resolve("bans.yml");
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        this.yaml = new Yaml(options);
        load();
    }

    @SuppressWarnings("unchecked")
    private void load() {
        warnings.clear();
        bans.clear();
        banCounts.clear();
        if (Files.exists(warningsPath)) {
            try {
                Object raw = yaml.load(Files.readString(warningsPath));
                if (raw instanceof Map<?, ?> map) {
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        try {
                            UUID uuid = UUID.fromString(entry.getKey().toString());
                            Object value = entry.getValue();
                            if (value instanceof Number number) {
                                warnings.put(uuid, number.longValue());
                            }
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
            } catch (IOException ignored) {
            }
        }
        if (Files.exists(bansPath)) {
            try {
                Object raw = yaml.load(Files.readString(bansPath));
                if (raw instanceof Map<?, ?> root) {
                    Object counts = root.get("ban-counts");
                    if (counts instanceof Map<?, ?> countMap) {
                        for (Map.Entry<?, ?> entry : countMap.entrySet()) {
                            try {
                                banCounts.put(UUID.fromString(entry.getKey().toString()),
                                        Integer.parseInt(entry.getValue().toString()));
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                    Object active = root.get("active");
                    if (active instanceof Map<?, ?> activeMap) {
                        for (Map.Entry<?, ?> entry : activeMap.entrySet()) {
                            try {
                                UUID uuid = UUID.fromString(entry.getKey().toString());
                                if (entry.getValue() instanceof Map<?, ?> banMap) {
                                    String detection = String.valueOf(banMap.get("detection"));
                                    String reason = String.valueOf(banMap.get("reason"));
                                    long expiresAt = Long.parseLong(String.valueOf(banMap.get("expires-at")));
                                    int offense = Integer.parseInt(String.valueOf(
                                            banMap.containsKey("offense") ? banMap.get("offense") : 0));
                                    String name = banMap.get("name") != null ? String.valueOf(banMap.get("name")) : "";
                                    String id = banMap.get("id") != null ? String.valueOf(banMap.get("id")) : nextBanId();
                                    ActiveBan ban = new ActiveBan(name, id, detection, reason, expiresAt, offense);
                                    if (ban.isActive()) {
                                        bans.put(uuid, ban);
                                    } else {
                                        warnings.remove(uuid);
                                        banCounts.remove(uuid);
                                    }
                                }
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                }
            } catch (IOException ignored) {
            }
        }
        saveWarnings();
        saveBans();
    }

    boolean hasWarning(UUID uuid) {
        return warnings.containsKey(uuid);
    }

    void markWarned(UUID uuid) {
        if (warnings.putIfAbsent(uuid, System.currentTimeMillis()) == null) {
            saveWarnings();
        }
    }

    /** Clears warn/ban state so the next cheat detection starts at warning again. */
    boolean resetCycle(UUID uuid) {
        boolean changed = warnings.remove(uuid) != null
                | banCounts.remove(uuid) != null
                | bans.remove(uuid) != null;
        if (changed) {
            saveWarnings();
            saveBans();
        }
        return changed;
    }

    Optional<ActiveBan> activeBan(UUID uuid) {
        ActiveBan ban = bans.get(uuid);
        if (ban == null) {
            return Optional.empty();
        }
        if (!ban.isActive()) {
            resetCycle(uuid);
            return Optional.empty();
        }
        return Optional.of(ban);
    }

    ActiveBan recordBan(UUID uuid, String name, String detection, String reason, long expiresAt) {
        warnings.remove(uuid);
        saveWarnings();
        int offense = banCounts.merge(uuid, 1, Integer::sum);
        ActiveBan ban = new ActiveBan(name, nextBanId(), detection, reason, expiresAt, offense);
        bans.put(uuid, ban);
        saveBans();
        return ban;
    }

    int priorBanCount(UUID uuid) {
        return banCounts.getOrDefault(uuid, 0);
    }

    int nextBanIndex(UUID uuid) {
        return Math.min(priorBanCount(uuid), Integer.MAX_VALUE);
    }

    private void saveWarnings() {
        Map<String, Long> payload = new LinkedHashMap<>();
        for (Map.Entry<UUID, Long> entry : warnings.entrySet()) {
            payload.put(entry.getKey().toString(), entry.getValue());
        }
        writeYaml(warningsPath, payload);
    }

    private void saveBans() {
        Map<String, Object> payload = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map.Entry<UUID, Integer> entry : banCounts.entrySet()) {
            counts.put(entry.getKey().toString(), entry.getValue());
        }
        payload.put("ban-counts", counts);

        Map<String, Object> active = new LinkedHashMap<>();
        for (Map.Entry<UUID, ActiveBan> entry : bans.entrySet()) {
            ActiveBan ban = entry.getValue();
            if (!ban.isActive()) {
                continue;
            }
            Map<String, Object> banMap = new LinkedHashMap<>();
            banMap.put("name", ban.name());
            banMap.put("id", ban.id());
            banMap.put("detection", ban.detection());
            banMap.put("reason", ban.reason());
            banMap.put("expires-at", ban.expiresAt());
            banMap.put("offense", ban.offenseCount());
            active.put(entry.getKey().toString(), banMap);
        }
        payload.put("active", active);
        writeYaml(bansPath, payload);
    }

    private void writeYaml(Path path, Map<?, ?> payload) {
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                yaml.dump(payload, writer);
            }
        } catch (IOException ignored) {
        }
    }
}
