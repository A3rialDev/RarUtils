package net.rarsmp.rarutils.social;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PrivateMessageService {

    private final RarUtils plugin;
    private final Map<UUID, Set<UUID>> blocks = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> lastPartner = new ConcurrentHashMap<>();

    public PrivateMessageService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        blocks.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("player-blocks", "data/player-blocks.yml");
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
        FileConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, Set<UUID>> entry : blocks.entrySet()) {
            config.set("blocks." + entry.getKey(), entry.getValue().stream().map(UUID::toString).toList());
        }
        plugin.getYamlBlobStore().saveYamlSync("player-blocks", config);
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
