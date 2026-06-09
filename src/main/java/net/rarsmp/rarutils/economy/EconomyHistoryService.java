package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

public final class EconomyHistoryService {

    private final RarUtils plugin;
    private final List<EconomyHistoryEntry> entries = new ArrayList<>();
    private final AtomicLong nextId = new AtomicLong(1);
    private File storageFile;

    public EconomyHistoryService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        entries.clear();
        storageFile = new File(plugin.getDataFolder(), "economy-history.yml");
        if (!storageFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(storageFile);
        long highestId = 0;
        for (Map<?, ?> raw : config.getMapList("entries")) {
            EconomyHistoryEntry entry = fromMap(raw);
            if (entry != null) {
                entries.add(entry);
                highestId = Math.max(highestId, entry.id());
            }
        }
        nextId.set(highestId + 1);
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "economy-history.yml");
        }
        FileConfiguration config = new YamlConfiguration();
        List<Map<String, Object>> serialized = new ArrayList<>(entries.size());
        for (EconomyHistoryEntry entry : entries) {
            serialized.add(toMap(entry));
        }
        config.set("entries", serialized);
        try {
            config.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save economy history", exception);
        }
    }

    public void log(UUID targetUuid, String targetName, UUID actorUuid, String actorName,
                    EconomyHistoryType type, double amount, double balanceAfter, String detail) {
        addEntry(new EconomyHistoryEntry(
                nextId.getAndIncrement(),
                targetUuid,
                targetName,
                actorUuid,
                actorName,
                type,
                amount,
                balanceAfter,
                detail,
                System.currentTimeMillis()
        ));
    }

    private void addEntry(EconomyHistoryEntry entry) {
        entries.add(entry);
        plugin.getAsyncExecutor().debouncedSave("economy-history", this::save);
    }

    public List<EconomyHistoryEntry> query(UUID targetUuid) {
        List<EconomyHistoryEntry> result = new ArrayList<>();
        for (EconomyHistoryEntry entry : entries) {
            if (entry.targetUuid().equals(targetUuid)) {
                result.add(entry);
            }
        }
        result.sort(Comparator.comparingLong(EconomyHistoryEntry::timestamp).reversed());
        return result;
    }

    public int pageCount(int total, int pageSize) {
        if (pageSize <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(total / (double) pageSize));
    }

    public List<EconomyHistoryEntry> page(List<EconomyHistoryEntry> entries, int page, int pageSize) {
        int from = page * pageSize;
        if (from >= entries.size()) {
            return List.of();
        }
        int to = Math.min(from + pageSize, entries.size());
        return entries.subList(from, to);
    }

    public UUID findTargetUuid(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline.getUniqueId();
        }
        return null;
    }

    public String findTargetName(UUID uuid, String fallback) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        return offline.getName() != null ? offline.getName() : fallback;
    }

    private EconomyHistoryEntry fromMap(Map<?, ?> raw) {
        try {
            EconomyHistoryType type = EconomyHistoryType.valueOf(String.valueOf(raw.get("type")));
            return new EconomyHistoryEntry(
                    ((Number) raw.get("id")).longValue(),
                    UUID.fromString(String.valueOf(raw.get("target-uuid"))),
                    String.valueOf(raw.get("target-name")),
                    UUID.fromString(String.valueOf(raw.get("actor-uuid"))),
                    String.valueOf(raw.get("actor-name")),
                    type,
                    ((Number) raw.get("amount")).doubleValue(),
                    ((Number) raw.get("balance-after")).doubleValue(),
                    raw.get("detail") == null ? "" : String.valueOf(raw.get("detail")),
                    ((Number) raw.get("timestamp")).longValue()
            );
        } catch (Exception ex) {
            return null;
        }
    }

    private Map<String, Object> toMap(EconomyHistoryEntry entry) {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("id", entry.id());
        map.put("target-uuid", entry.targetUuid().toString());
        map.put("target-name", entry.targetName());
        map.put("actor-uuid", entry.actorUuid().toString());
        map.put("actor-name", entry.actorName());
        map.put("type", entry.type().name());
        map.put("amount", entry.amount());
        map.put("balance-after", entry.balanceAfter());
        map.put("detail", entry.detail() == null ? "" : entry.detail());
        map.put("timestamp", entry.timestamp());
        return map;
    }

    public String formatType(EconomyHistoryType type) {
        return type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
