package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * True punishment immunity (ban, mute, voice-mute — everything). Ops-only by design:
 * an operator is immune by default but may exclude themselves, and only ops may add or
 * remove others. Rank/permission never grants immunity, so a compromised or rogue admin
 * stays bannable by anyone above them.
 */
public final class PunishmentBypassService {

    private final RarUtils plugin;
    /** Explicit overrides. Absent = default (isOp). Present = the stored boolean. */
    private final Map<UUID, Boolean> overrides = new ConcurrentHashMap<>();
    private FileConfiguration store;

    public PunishmentBypassService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    private void load() {
        store = plugin.getYamlBlobStore().loadYaml("punishment-bypass", "data/punishment-bypass.yml");
        overrides.clear();
        for (String key : store.getKeys(false)) {
            try {
                overrides.put(UUID.fromString(key), store.getBoolean(key));
            } catch (IllegalArgumentException ignored) {
                // skip invalid keys
            }
        }
    }

    /** Whether this player is immune to all punishments right now. */
    public boolean isImmune(Player player) {
        if (player == null) {
            return false;
        }
        Boolean override = overrides.get(player.getUniqueId());
        if (override != null) {
            return override;
        }
        return player.isOp();
    }

    public boolean isImmune(OfflinePlayer player) {
        if (player == null) {
            return false;
        }
        Boolean override = overrides.get(player.getUniqueId());
        if (override != null) {
            return override;
        }
        return player.isOp();
    }

    /** Grant immunity. Returns false if already immune. */
    public boolean grant(UUID uuid, boolean currentlyOp) {
        boolean already = overrides.containsKey(uuid) ? overrides.get(uuid) : currentlyOp;
        if (already) {
            return false;
        }
        set(uuid, true);
        return true;
    }

    /** Remove immunity (including from an op who wants to exclude themselves). Returns false if already not immune. */
    public boolean revoke(UUID uuid, boolean currentlyOp) {
        boolean already = overrides.containsKey(uuid) ? overrides.get(uuid) : currentlyOp;
        if (!already) {
            return false;
        }
        set(uuid, false);
        return true;
    }

    private void set(UUID uuid, boolean value) {
        overrides.put(uuid, value);
        store.set(uuid.toString(), value);
        plugin.getYamlBlobStore().saveYamlAsync("punishment-bypass", store, "punishment-bypass");
    }

    public Map<UUID, Boolean> overrides() {
        return Map.copyOf(overrides);
    }
}
