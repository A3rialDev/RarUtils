package net.rarsmp.rarutils.spawn;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpawnCooldownService {

    public static final String BYPASS_PERMISSION = "rarutils.spawn.bypass.cooldown";

    private final RarUtils plugin;
    private final Map<UUID, Long> expiryByPlayer = new ConcurrentHashMap<>();

    public SpawnCooldownService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isOnCooldown(Player player) {
        if (player.hasPermission(BYPASS_PERMISSION)) {
            return false;
        }
        Long expiry = expiryByPlayer.get(player.getUniqueId());
        if (expiry == null) {
            return false;
        }
        if (System.currentTimeMillis() >= expiry) {
            expiryByPlayer.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    public int getRemainingSeconds(Player player) {
        if (player.hasPermission(BYPASS_PERMISSION)) {
            return 0;
        }
        Long expiry = expiryByPlayer.get(player.getUniqueId());
        if (expiry == null) {
            return 0;
        }
        long remainingMs = expiry - System.currentTimeMillis();
        if (remainingMs <= 0) {
            expiryByPlayer.remove(player.getUniqueId());
            return 0;
        }
        return (int) Math.ceil(remainingMs / 1000.0);
    }

    public void applyCooldown(Player player) {
        if (player.hasPermission(BYPASS_PERMISSION)) {
            return;
        }
        FileConfiguration config = plugin.getSpawnConfig();
        int seconds = config.getInt("teleport.cooldown", 0);
        if (seconds <= 0) {
            return;
        }
        expiryByPlayer.put(player.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
    }

    public void clearAll() {
        expiryByPlayer.clear();
    }
}
