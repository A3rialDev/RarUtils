package net.rarsmp.rarutils.social;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PrivateMessageService {

    private final RarUtils plugin;
    private final File file;
    private final Map<UUID, Set<UUID>> blocks = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastPartner = new ConcurrentHashMap<>();

    public PrivateMessageService(RarUtils plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/player-blocks.yml");
        load();
    }

    public void load() {
        blocks.clear();
        if (!file.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        var blocksSection = config.getConfigurationSection("blocks");
        if (blocksSection == null) {
            return;
        }
        for (String key : blocksSection.getKeys(false)) {
            UUID owner;
            try {
                owner = UUID.fromString(key);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            Set<UUID> blocked = new HashSet<>();
            for (String raw : config.getStringList("blocks." + key)) {
                try {
                    blocked.add(UUID.fromString(raw));
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (!blocked.isEmpty()) {
                blocks.put(owner, blocked);
            }
        }
    }

    public void save() {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        FileConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, Set<UUID>> entry : blocks.entrySet()) {
            config.set("blocks." + entry.getKey(), entry.getValue().stream().map(UUID::toString).toList());
        }
        try {
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save player blocks: " + ex.getMessage());
        }
    }

    public void shutdown() {
        save();
        blocks.clear();
        lastPartner.clear();
    }

    private void scheduleSave() {
        plugin.getAsyncExecutor().debouncedSave("player-blocks", this::save);
    }

    public boolean isBlocked(UUID owner, UUID target) {
        Set<UUID> set = blocks.get(owner);
        return set != null && set.contains(target);
    }

    public boolean eitherBlocked(UUID one, UUID two) {
        return isBlocked(one, two) || isBlocked(two, one);
    }

    public boolean block(UUID owner, UUID target) {
        boolean added = blocks.computeIfAbsent(owner, ignored -> ConcurrentHashMap.newKeySet()).add(target);
        if (added) {
            scheduleSave();
        }
        return added;
    }

    public boolean unblock(UUID owner, UUID target) {
        Set<UUID> set = blocks.get(owner);
        if (set == null) {
            return false;
        }
        boolean removed = set.remove(target);
        if (set.isEmpty()) {
            blocks.remove(owner);
        }
        if (removed) {
            scheduleSave();
        }
        return removed;
    }

    public void setLastPartner(UUID player, UUID partner) {
        lastPartner.put(player, partner);
    }

    public UUID getLastPartner(UUID player) {
        return lastPartner.get(player);
    }

    public OfflinePlayer resolveOffline(String input) {
        Player online = Bukkit.getPlayer(input);
        if (online != null) {
            return online;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline;
        }
        return null;
    }

    public Set<UUID> getBlocked(UUID owner) {
        return Collections.unmodifiableSet(blocks.getOrDefault(owner, Set.of()));
    }
}
