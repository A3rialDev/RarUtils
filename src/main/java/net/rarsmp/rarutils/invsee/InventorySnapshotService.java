package net.rarsmp.rarutils.invsee;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

public final class InventorySnapshotService {

    private final RarUtils plugin;
    private final List<InventorySnapshot> snapshots = new ArrayList<>();
    private final Map<UUID, String> lastFingerprint = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);
    private File storageFile;

    public InventorySnapshotService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        snapshots.clear();
        lastFingerprint.clear();
        storageFile = new File(plugin.getDataFolder(), "data/inventory-snapshots.yml");
        if (!storageFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(storageFile);
        nextId.set(config.getLong("next-id", 1));
        List<Map<?, ?>> rawEntries = config.getMapList("entries");
        long highestId = 0;
        for (Map<?, ?> raw : rawEntries) {
            InventorySnapshot snapshot = fromMap(raw);
            if (snapshot != null) {
                snapshots.add(snapshot);
                highestId = Math.max(highestId, snapshot.id());
            }
        }
        nextId.set(Math.max(nextId.get(), highestId + 1));
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "data/inventory-snapshots.yml");
        }
        FileConfiguration config = new YamlConfiguration();
        config.set("next-id", nextId.get());
        List<Map<String, Object>> serialized = new ArrayList<>(snapshots.size());
        for (InventorySnapshot snapshot : snapshots) {
            serialized.add(toMap(snapshot));
        }
        config.set("entries", serialized);
        try {
            storageFile.getParentFile().mkdirs();
            config.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save inventory snapshots", exception);
        }
    }

    public void snapshot(Player player, InventorySnapshotReason reason) {
        snapshot(player.getUniqueId(), player.getName(), PlayerInventoryLayout.capture(player), reason);
        lastFingerprint.put(player.getUniqueId(), fingerprint(PlayerInventoryLayout.capture(player)));
    }

    public void snapshotIfChanged(Player player, InventorySnapshotReason reason) {
        ItemStack[] contents = PlayerInventoryLayout.capture(player);
        String fingerprint = fingerprint(contents);
        String previous = lastFingerprint.put(player.getUniqueId(), fingerprint);
        if (previous != null && previous.equals(fingerprint)) {
            return;
        }
        snapshot(player.getUniqueId(), player.getName(), contents, reason);
    }

    public void snapshot(UUID playerUuid, String playerName, ItemStack[] contents, InventorySnapshotReason reason) {
        InventorySnapshot snapshot = new InventorySnapshot(
                nextId.getAndIncrement(),
                playerUuid,
                playerName,
                reason,
                System.currentTimeMillis(),
                cloneContents(contents));
        snapshots.add(snapshot);
        prune(playerUuid);
        plugin.getAsyncExecutor().debouncedSave("inventory-snapshots", this::save);
    }

    public boolean restore(Player target, long snapshotId) {
        InventorySnapshot snapshot = get(snapshotId);
        if (snapshot == null || !snapshot.playerUuid().equals(target.getUniqueId())) {
            return false;
        }
        snapshot(target, InventorySnapshotReason.ROLLBACK);
        PlayerInventoryLayout.apply(target, snapshot.contents());
        lastFingerprint.put(target.getUniqueId(), fingerprint(snapshot.contents()));
        return true;
    }

    public InventorySnapshot get(long id) {
        for (InventorySnapshot snapshot : snapshots) {
            if (snapshot.id() == id) {
                return snapshot;
            }
        }
        return null;
    }

    public List<InventorySnapshot> query(UUID playerUuid) {
        List<InventorySnapshot> result = new ArrayList<>();
        for (InventorySnapshot snapshot : snapshots) {
            if (snapshot.playerUuid().equals(playerUuid)) {
                result.add(snapshot);
            }
        }
        result.sort(Comparator.comparingLong(InventorySnapshot::timestamp).reversed());
        return result;
    }

    public int pageCount(int total, int pageSize) {
        if (pageSize <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(total / (double) pageSize));
    }

    public List<InventorySnapshot> page(List<InventorySnapshot> entries, int page, int pageSize) {
        int from = Math.max(0, page) * pageSize;
        if (from >= entries.size()) {
            return List.of();
        }
        int to = Math.min(entries.size(), from + pageSize);
        return new ArrayList<>(entries.subList(from, to));
    }

    public void clearFingerprint(UUID uuid) {
        lastFingerprint.remove(uuid);
    }

    public UUID findTargetUuid(String input) {
        Player online = org.bukkit.Bukkit.getPlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }

        String needle = input.toLowerCase(Locale.ROOT);
        UUID uniqueMatch = null;
        for (InventorySnapshot snapshot : snapshots) {
            if (!snapshot.playerName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                continue;
            }
            if (uniqueMatch != null && !uniqueMatch.equals(snapshot.playerUuid())) {
                return null;
            }
            uniqueMatch = snapshot.playerUuid();
        }
        if (uniqueMatch != null) {
            return uniqueMatch;
        }

        org.bukkit.OfflinePlayer offline = org.bukkit.Bukkit.getOfflinePlayer(input);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline.getUniqueId();
        }
        return null;
    }

    public String findTargetName(UUID uuid, String fallback) {
        for (InventorySnapshot snapshot : snapshots) {
            if (snapshot.playerUuid().equals(uuid)) {
                return snapshot.playerName();
            }
        }
        org.bukkit.OfflinePlayer offline = org.bukkit.Bukkit.getOfflinePlayer(uuid);
        return offline.getName() != null ? offline.getName() : fallback;
    }

    public boolean hasMultipleStoredMatches(String input) {
        String needle = input.toLowerCase(Locale.ROOT);
        UUID match = null;
        for (InventorySnapshot snapshot : snapshots) {
            if (!snapshot.playerName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                continue;
            }
            if (match != null && !match.equals(snapshot.playerUuid())) {
                return true;
            }
            match = snapshot.playerUuid();
        }
        return false;
    }

    private void prune(UUID playerUuid) {
        int max = plugin.getInvSeeConfig().getInt("snapshots.max-per-player", 64);
        List<InventorySnapshot> playerSnapshots = query(playerUuid);
        if (playerSnapshots.size() <= max) {
            return;
        }
        List<Long> keepIds = new ArrayList<>();
        for (int i = 0; i < max; i++) {
            keepIds.add(playerSnapshots.get(i).id());
        }
        snapshots.removeIf(snapshot -> snapshot.playerUuid().equals(playerUuid) && !keepIds.contains(snapshot.id()));
    }

    private static ItemStack[] cloneContents(ItemStack[] contents) {
        ItemStack[] cloned = new ItemStack[PlayerInventoryLayout.MAPPED_SLOTS];
        for (int i = 0; i < cloned.length; i++) {
            ItemStack item = i < contents.length ? contents[i] : null;
            cloned[i] = item == null || item.getType().isAir() ? null : item.clone();
        }
        return cloned;
    }

    private static String fingerprint(ItemStack[] contents) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType().isAir()) {
                builder.append(i).append(":air;");
                continue;
            }
            builder.append(i).append(':').append(item.getType().name())
                    .append('x').append(item.getAmount()).append(';');
        }
        return builder.toString();
    }

    private InventorySnapshot fromMap(Map<?, ?> raw) {
        try {
            List<ItemStack> items = new ArrayList<>();
            List<?> rawItems = (List<?>) raw.get("items");
            if (rawItems != null) {
                for (Object entry : rawItems) {
                    if (entry instanceof Map<?, ?> map) {
                        @SuppressWarnings("unchecked")
                        ItemStack item = ItemStack.deserialize((Map<String, Object>) map);
                        items.add(item);
                    }
                }
            }
            ItemStack[] contents = new ItemStack[PlayerInventoryLayout.MAPPED_SLOTS];
            for (int i = 0; i < contents.length; i++) {
                contents[i] = i < items.size() ? items.get(i) : null;
            }
            return new InventorySnapshot(
                    longValue(raw.get("id")),
                    UUID.fromString(String.valueOf(raw.get("player-uuid"))),
                    String.valueOf(raw.get("player-name")),
                    InventorySnapshotReason.valueOf(String.valueOf(raw.get("reason"))),
                    longValue(raw.get("timestamp")),
                    contents);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private Map<String, Object> toMap(InventorySnapshot snapshot) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", snapshot.id());
        map.put("player-uuid", snapshot.playerUuid().toString());
        map.put("player-name", snapshot.playerName());
        map.put("reason", snapshot.reason().name());
        map.put("timestamp", snapshot.timestamp());
        List<Map<String, Object>> items = new ArrayList<>();
        for (ItemStack item : snapshot.contents()) {
            if (item == null || item.getType().isAir()) {
                items.add(null);
            } else {
                items.add(item.serialize());
            }
        }
        map.put("items", items);
        return map;
    }

    private long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }
}
