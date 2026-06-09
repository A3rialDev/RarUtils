package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CommandCooldownService {

    private final RarUtils plugin;
    private final Map<String, Long> lastUse = new ConcurrentHashMap<>();
    private FileConfiguration config;
    private Set<String> commands = Set.of();

    public CommandCooldownService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/commands/commandcooldown.yml");
        Set<String> loaded = new HashSet<>();
        for (String command : config.getStringList("commands")) {
            loaded.add(normalize(command));
        }
        commands = Set.copyOf(loaded);
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    public boolean canBypass(Player player) {
        return player.hasPermission(config.getString("bypass-permission", "rarutils.commandcooldown.bypass"));
    }

    public boolean isTracked(String baseCommand) {
        return commands.contains(normalize(baseCommand));
    }

    public double remainingSeconds(Player player, String baseCommand) {
        String key = key(player.getUniqueId(), baseCommand);
        Long last = lastUse.get(key);
        if (last == null) {
            return 0.0;
        }
        long elapsed = System.currentTimeMillis() - last;
        long cooldownMs = cooldownMillis();
        if (elapsed >= cooldownMs) {
            return 0.0;
        }
        return (cooldownMs - elapsed) / 1000.0;
    }

    public boolean isOnCooldown(Player player, String baseCommand) {
        return remainingSeconds(player, baseCommand) > 0.0;
    }

    public void record(Player player, String baseCommand) {
        lastUse.put(key(player.getUniqueId(), baseCommand), System.currentTimeMillis());
    }

    public void clear(Player player) {
        UUID uuid = player.getUniqueId();
        lastUse.keySet().removeIf(key -> key.startsWith(uuid + ":"));
    }

    public long cooldownMillis() {
        return config.getLong("cooldown-seconds", 3L) * 1000L;
    }

    public String formatRemaining(double seconds) {
        if (seconds >= 10.0) {
            return ((int) Math.ceil(seconds)) + "s";
        }
        return String.format(Locale.US, "%.1fs", Math.max(0.1, seconds));
    }

    public String baseCommand(String commandLine) {
        if (commandLine == null || commandLine.isBlank()) {
            return "";
        }
        String trimmed = commandLine.trim();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        int space = trimmed.indexOf(' ');
        if (space >= 0) {
            trimmed = trimmed.substring(0, space);
        }
        return normalize(trimmed);
    }

    public String normalize(String command) {
        if (command == null) {
            return "";
        }
        String normalized = command.toLowerCase(Locale.ROOT);
        int colon = normalized.indexOf(':');
        if (colon >= 0 && colon < normalized.length() - 1) {
            normalized = normalized.substring(colon + 1);
        }
        return normalized;
    }

    private String key(UUID uuid, String baseCommand) {
        return uuid + ":" + normalize(baseCommand);
    }
}
