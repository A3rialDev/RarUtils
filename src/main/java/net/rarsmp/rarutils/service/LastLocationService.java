package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class LastLocationService implements Listener {

    public record LocationRecord(String name, String world, double x, double y, double z, float yaw, float pitch) {
        public Location toLocation() {
            World w = Bukkit.getWorld(world);
            return w != null ? new Location(w, x, y, z, yaw, pitch) : null;
        }
    }

    private final RarUtils plugin;
    private final Map<UUID, LocationRecord> byUuid = new ConcurrentHashMap<>();
    private final Map<String, UUID> nameIndex = new ConcurrentHashMap<>();
    private File storageFile;

    public LastLocationService(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        record(event.getPlayer());
    }

    public LocationRecord getLastLocation(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        UUID exact = null;
        UUID prefix = null;
        int count = 0;
        for (Map.Entry<String, UUID> entry : nameIndex.entrySet()) {
            if (entry.getKey().equals(lower)) {
                exact = entry.getValue();
                break;
            }
            if (entry.getKey().startsWith(lower)) {
                prefix = entry.getValue();
                count++;
            }
        }
        UUID resolved = exact != null ? exact : (count == 1 ? prefix : null);
        return resolved != null ? byUuid.get(resolved) : null;
    }

    public boolean hasMultipleOfflineMatches(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        int count = 0;
        for (String stored : nameIndex.keySet()) {
            if (stored.startsWith(lower)) {
                count++;
            }
        }
        return count > 1;
    }

    public List<String> matchNames(String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, UUID> entry : nameIndex.entrySet()) {
            if (entry.getKey().startsWith(lower)) {
                LocationRecord record = byUuid.get(entry.getValue());
                if (record != null) {
                    names.add(record.name());
                }
            }
        }
        return names;
    }

    public void load() {
        byUuid.clear();
        nameIndex.clear();
        storageFile = new File(plugin.getDataFolder(), "last-locations.yml");
        if (!storageFile.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(storageFile);
        for (Map<?, ?> raw : config.getMapList("entries")) {
            try {
                UUID uuid = UUID.fromString(String.valueOf(raw.get("uuid")));
                String name = String.valueOf(raw.get("name"));
                String world = String.valueOf(raw.get("world"));
                double x = ((Number) raw.get("x")).doubleValue();
                double y = ((Number) raw.get("y")).doubleValue();
                double z = ((Number) raw.get("z")).doubleValue();
                float yaw = ((Number) raw.get("yaw")).floatValue();
                float pitch = ((Number) raw.get("pitch")).floatValue();
                byUuid.put(uuid, new LocationRecord(name, world, x, y, z, yaw, pitch));
                nameIndex.put(name.toLowerCase(Locale.ROOT), uuid);
            } catch (Exception ignored) {
            }
        }
    }

    public void shutdown() {
        saveToFile();
    }

    private void record(Player player) {
        Location loc = player.getLocation();
        if (loc.getWorld() == null) {
            return;
        }
        LocationRecord entry = new LocationRecord(
                player.getName(),
                loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(),
                loc.getYaw(), loc.getPitch()
        );
        byUuid.put(player.getUniqueId(), entry);
        nameIndex.put(player.getName().toLowerCase(Locale.ROOT), player.getUniqueId());
        plugin.getAsyncExecutor().debouncedSave("last-locations", this::saveToFile);
    }

    private void saveToFile() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "last-locations.yml");
        }
        FileConfiguration config = new YamlConfiguration();
        List<Map<String, Object>> serialized = new ArrayList<>(byUuid.size());
        for (Map.Entry<UUID, LocationRecord> entry : byUuid.entrySet()) {
            LocationRecord r = entry.getValue();
            Map<String, Object> map = new HashMap<>();
            map.put("uuid", entry.getKey().toString());
            map.put("name", r.name());
            map.put("world", r.world());
            map.put("x", r.x());
            map.put("y", r.y());
            map.put("z", r.z());
            map.put("yaw", r.yaw());
            map.put("pitch", r.pitch());
            serialized.add(map);
        }
        config.set("entries", serialized);
        try {
            config.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save last locations", exception);
        }
    }
}
