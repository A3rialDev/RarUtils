package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class DuelArenaService {

    private final RarUtils plugin;
    private String arenaWorld;
    private final Map<String, DuelArena> arenas = new LinkedHashMap<>();

    public DuelArenaService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration config = plugin.getDuelConfig();
        arenaWorld = config.getString("arenas.world", "");
        arenas.clear();
        var section = config.getConfigurationSection("arenas.list");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                DuelArena arena = DuelArena.fromSection(key, section.getConfigurationSection(key));
                if (arena != null) {
                    arenas.put(key.toLowerCase(Locale.ROOT), arena);
                }
            }
        }
    }

    public String arenaWorld() {
        return arenaWorld;
    }

    public List<String> arenaNames() {
        return new ArrayList<>(arenas.keySet());
    }

    public Optional<DuelArena> getArena(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(arenas.get(name.toLowerCase(Locale.ROOT)));
    }

    public Optional<DuelArena> randomArena() {
        List<DuelArena> ready = arenas.values().stream().filter(DuelArena::isReady).toList();
        if (ready.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(ready.get(ThreadLocalRandom.current().nextInt(ready.size())));
    }

    public boolean createArena(Player player, String arenaName) {
        if (arenaName == null || arenaName.isBlank()) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-create-usage");
            return false;
        }
        String key = arenaName.toLowerCase(Locale.ROOT);
        if (arenas.containsKey(key)) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-exists", "{arena}", arenaName);
            return false;
        }
        String world = arenaWorld != null && !arenaWorld.isBlank()
                ? arenaWorld
                : player.getWorld().getName();
        if (arenaWorld == null || arenaWorld.isBlank()) {
            arenaWorld = world;
        }
        String region = arenaName.toUpperCase(Locale.ROOT);
        String biome = player.getLocation().getBlock().getBiome().getKey().getKey().replace('_', ' ');
        DuelArena arena = new DuelArena(
                key, world,
                0, 64, 0, 0, 0,
                0, 64, 0, 0, 0,
                region, biome,
                false, false
        );
        arenas.put(key, arena);
        save();
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-created",
                "{arena}", arenaName, "{world}", world);
        return true;
    }

    public boolean setArenaWorld(Player player) {
        arenaWorld = player.getWorld().getName();
        save();
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-world-set",
                "{world}", arenaWorld);
        return true;
    }

    public boolean setPosition(Player player, String arenaName, int point) {
        if (arenaWorld == null || arenaWorld.isBlank()) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-world-missing");
            return false;
        }
        String key = arenaName.toLowerCase(Locale.ROOT);
        DuelArena existing = arenas.get(key);
        if (existing == null) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-not-found", "{arena}", arenaName);
            return false;
        }
        Location loc = player.getLocation();
        String biome = loc.getBlock().getBiome().getKey().getKey().replace('_', ' ');
        DuelArena updated;
        if (point == 1) {
            updated = new DuelArena(key, arenaWorld,
                    loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch(),
                    existing.pos2X(), existing.pos2Y(), existing.pos2Z(), existing.pos2Yaw(), existing.pos2Pitch(),
                    existing.regionLabel(), existing.biomeLabel(),
                    true, existing.pos2Set());
        } else {
            updated = new DuelArena(key, arenaWorld,
                    existing.pos1X(), existing.pos1Y(), existing.pos1Z(), existing.pos1Yaw(), existing.pos1Pitch(),
                    loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch(),
                    existing.regionLabel(), biome.isBlank() ? existing.biomeLabel() : biome,
                    existing.pos1Set(), true);
        }
        arenas.put(key, updated);
        save();
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), point == 1 ? "arena-pos1-set" : "arena-pos2-set",
                "{arena}", arenaName);
        if (updated.isReady()) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "arena-ready", "{arena}", arenaName);
        }
        return true;
    }

    public boolean teleportPair(Player one, Player two, DuelArena arena) {
        Location first = arena.pos1();
        Location second = arena.pos2();
        if (first == null || second == null) {
            return false;
        }
        one.teleport(first);
        two.teleport(second);
        return true;
    }

    private void save() {
        File file = new File(plugin.getDataFolder(), "data/duel-arenas.yml");
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("world", arenaWorld);
        var list = yaml.createSection("list");
        for (DuelArena arena : arenas.values()) {
            arena.write(list.createSection(arena.name()));
        }
        plugin.getDuelConfig().set("arenas.world", arenaWorld);
        var configList = plugin.getDuelConfig().createSection("arenas.list");
        for (DuelArena arena : arenas.values()) {
            arena.write(configList.createSection(arena.name()));
        }
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save duel arenas: " + ex.getMessage());
        }
    }
}
