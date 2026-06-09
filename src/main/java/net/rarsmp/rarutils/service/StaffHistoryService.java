package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryEntry;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

public final class StaffHistoryService {

    private final RarUtils plugin;
    private final List<StaffHistoryEntry> entries = new ArrayList<>();
    private final AtomicLong nextId = new AtomicLong(1);
    private File storageFile;

    public StaffHistoryService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        entries.clear();
        storageFile = new File(plugin.getDataFolder(), "staff-history.yml");
        if (!storageFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(storageFile);
        List<Map<?, ?>> rawEntries = config.getMapList("entries");
        long highestId = 0;
        for (Map<?, ?> raw : rawEntries) {
            StaffHistoryEntry entry = fromMap(raw);
            if (entry != null) {
                entries.add(entry);
                highestId = Math.max(highestId, entry.id());
            }
        }
        nextId.set(highestId + 1);
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "staff-history.yml");
        }
        FileConfiguration config = new YamlConfiguration();
        List<Map<String, Object>> serialized = new ArrayList<>(entries.size());
        for (StaffHistoryEntry entry : entries) {
            serialized.add(toMap(entry));
        }
        config.set("entries", serialized);
        try {
            config.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save staff history", exception);
        }
    }

    public void logStaffAction(Player staff, Player target, String command, String detail, StaffHistoryType type, boolean positive) {
        logStaffAction(staff.getUniqueId(), staff.getName(), target, command, detail, type, positive);
    }

    public void logStaffAction(UUID staffUuid, String staffName, Player target, String command, String detail, StaffHistoryType type, boolean positive) {
        addEntry(new StaffHistoryEntry(
                nextId.getAndIncrement(),
                target.getUniqueId(),
                target.getName(),
                staffUuid,
                staffName,
                command,
                detail,
                type,
                System.currentTimeMillis(),
                positive
        ));
    }

    public void logWorldChange(Player target, String fromWorld, String toWorld) {
        addEntry(new StaffHistoryEntry(
                nextId.getAndIncrement(),
                target.getUniqueId(),
                target.getName(),
                target.getUniqueId(),
                "System",
                "World Change",
                "Changed world from " + fromWorld + " to " + toWorld,
                StaffHistoryType.WORLD_CHANGE,
                System.currentTimeMillis(),
                true
        ));
    }

    public void logEvent(Player target, String command, String detail, boolean positive) {
        addEntry(new StaffHistoryEntry(
                nextId.getAndIncrement(),
                target.getUniqueId(),
                target.getName(),
                target.getUniqueId(),
                "System",
                command,
                detail,
                StaffHistoryType.EVENT,
                System.currentTimeMillis(),
                positive
        ));
    }

    private void addEntry(StaffHistoryEntry entry) {
        entries.add(entry);
        plugin.getAsyncExecutor().debouncedSave("staff-history", this::save);
    }

    public UUID findTargetUuid(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }

        String needle = input.toLowerCase(Locale.ROOT);
        UUID uniqueMatch = null;
        for (StaffHistoryEntry entry : entries) {
            if (entry.targetName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                if (uniqueMatch != null && !uniqueMatch.equals(entry.targetUuid())) {
                    return null;
                }
                uniqueMatch = entry.targetUuid();
            }
        }
        return uniqueMatch;
    }

    public String findTargetName(UUID uuid, String fallback) {
        for (StaffHistoryEntry entry : entries) {
            if (entry.targetUuid().equals(uuid)) {
                return entry.targetName();
            }
        }
        return fallback;
    }

    public boolean hasMultipleStoredMatches(String input) {
        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            return true;
        }
        String needle = input.toLowerCase(Locale.ROOT);
        UUID match = null;
        for (StaffHistoryEntry entry : entries) {
            if (entry.targetName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                if (match != null && !match.equals(entry.targetUuid())) {
                    return true;
                }
                match = entry.targetUuid();
            }
        }
        return false;
    }

    public List<StaffHistoryEntry> query(UUID targetUuid, StaffHistoryFilter filter, StaffHistorySort sort, String search) {
        List<StaffHistoryEntry> result = new ArrayList<>();
        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        for (StaffHistoryEntry entry : entries) {
            if (!entry.targetUuid().equals(targetUuid)) {
                continue;
            }
            if (!filter.matches(entry)) {
                continue;
            }
            if (!needle.isEmpty() && !matchesSearch(entry, needle)) {
                continue;
            }
            result.add(entry);
        }
        Comparator<StaffHistoryEntry> comparator = Comparator.comparingLong(StaffHistoryEntry::timestamp);
        if (sort == StaffHistorySort.NEWEST) {
            comparator = comparator.reversed();
        }
        result.sort(comparator);
        return result;
    }

    private boolean matchesSearch(StaffHistoryEntry entry, String needle) {
        return entry.command().toLowerCase(Locale.ROOT).contains(needle)
                || entry.detail().toLowerCase(Locale.ROOT).contains(needle);
    }

    public List<StaffHistoryEntry> query(UUID targetUuid, StaffHistoryFilter filter, StaffHistorySort sort) {
        return query(targetUuid, filter, sort, "");
    }

    public int pageCount(int totalEntries, int pageSize) {
        if (totalEntries == 0) {
            return 1;
        }
        return (int) Math.ceil(totalEntries / (double) pageSize);
    }

    public List<StaffHistoryEntry> page(List<StaffHistoryEntry> entries, int page, int pageSize) {
        int from = page * pageSize;
        if (from >= entries.size()) {
            return List.of();
        }
        int to = Math.min(from + pageSize, entries.size());
        return new ArrayList<>(entries.subList(from, to));
    }

    private StaffHistoryEntry fromMap(Map<?, ?> raw) {
        try {
            return new StaffHistoryEntry(
                    longValue(raw.get("id")),
                    UUID.fromString(String.valueOf(raw.get("target-uuid"))),
                    String.valueOf(raw.get("target-name")),
                    UUID.fromString(String.valueOf(raw.get("staff-uuid"))),
                    String.valueOf(raw.get("staff-name")),
                    String.valueOf(raw.get("command")),
                    String.valueOf(raw.get("detail")),
                    StaffHistoryType.valueOf(String.valueOf(raw.get("type"))),
                    longValue(raw.get("timestamp")),
                    Boolean.parseBoolean(String.valueOf(raw.get("positive")))
            );
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private Map<String, Object> toMap(StaffHistoryEntry entry) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", entry.id());
        map.put("target-uuid", entry.targetUuid().toString());
        map.put("target-name", entry.targetName());
        map.put("staff-uuid", entry.staffUuid().toString());
        map.put("staff-name", entry.staffName());
        map.put("command", entry.command());
        map.put("detail", entry.detail());
        map.put("type", entry.type().name());
        map.put("timestamp", entry.timestamp());
        map.put("positive", entry.positive());
        return map;
    }

    private long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }
}
