package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CommandCooldownService {

    private static final String GLOBAL_KEY = "__global__";

    private final RarUtils plugin;
    private final Map<String, Long> lastUse = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastNotifyAt = new ConcurrentHashMap<>();
    private final ThreadLocal<Boolean> recordedThisDispatch = ThreadLocal.withInitial(() -> false);
    private FileConfiguration config;
    private Set<String> commands = Set.of();
    private Set<String> excludedCommands = Set.of();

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
        Set<String> excluded = new HashSet<>();
        for (String command : config.getStringList("excluded-commands")) {
            excluded.add(normalize(command));
        }
        excludedCommands = Set.copyOf(excluded);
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
        String normalized = normalize(baseCommand);
        if (normalized.isEmpty()) {
            return false;
        }
        if (excludedCommands.contains(normalized)) {
            return false;
        }
        if (config.getBoolean("all-commands", false)) {
            return true;
        }
        return commands.contains(resolveTrackedCommand(baseCommand));
    }

    /**
     * Maps command labels and aliases to a tracked base name from config.
     */
    public String resolveTrackedCommand(String baseCommand) {
        String normalized = normalize(baseCommand);
        if (commands.contains(normalized)) {
            return normalized;
        }
        org.bukkit.command.PluginCommand command = plugin.getServer().getPluginCommand(normalized);
        if (command != null) {
            String primary = normalize(command.getName());
            if (commands.contains(primary)) {
                return primary;
            }
            for (String alias : command.getAliases()) {
                String aliasKey = normalize(alias);
                if (commands.contains(aliasKey)) {
                    return aliasKey;
                }
            }
        }
        return normalized;
    }

    /**
     * Checks cooldown without recording usage (for preprocess hooks).
     */
    public boolean checkCommand(Player player, String baseCommand) {
        if (!isEnabled() || canBypass(player)) {
            return true;
        }
        String base = resolveTrackedCommand(baseCommand);
        if (!isTracked(baseCommand)) {
            return true;
        }
        double remaining = remainingSeconds(player, base);
        if (remaining > 0.0) {
            notifyCooldown(player, remaining);
            return false;
        }
        return true;
    }

    /**
     * Returns {@code true} when the command may run. Tracked commands on cooldown return
     * {@code false} and show the configured action bar message.
     */
    public boolean allowCommand(Player player, String baseCommand) {
        if (!checkCommand(player, baseCommand)) {
            return false;
        }
        String base = resolveTrackedCommand(baseCommand);
        if (!isTracked(baseCommand)) {
            return true;
        }
        record(player, base);
        return true;
    }

    public double remainingSeconds(Player player, String baseCommand) {
        String key = storageKey(player.getUniqueId(), resolveTrackedCommand(baseCommand));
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
        lastUse.put(storageKey(player.getUniqueId(), resolveTrackedCommand(baseCommand)), System.currentTimeMillis());
    }

    /** Marks that cooldown was already recorded for the current command dispatch (Brigadier path). */
    public void markRecordedThisDispatch() {
        recordedThisDispatch.set(true);
    }

    /**
     * Returns {@code true} when Brigadier already recorded this dispatch, and clears the flag.
     */
    public boolean consumeRecordedThisDispatch() {
        boolean recorded = Boolean.TRUE.equals(recordedThisDispatch.get());
        recordedThisDispatch.remove();
        return recorded;
    }

    public void clearRecordedThisDispatch() {
        recordedThisDispatch.remove();
    }

    public void clear(Player player) {
        UUID uuid = player.getUniqueId();
        String prefix = uuid + ":";
        lastUse.keySet().removeIf(key -> key.startsWith(prefix));
        lastNotifyAt.remove(uuid);
    }

    public long cooldownMillis() {
        return Math.round(config.getDouble("cooldown-seconds", 3.0) * 1000.0);
    }

    public String formatRemaining(double seconds) {
        int whole = (int) Math.ceil(Math.max(0.0, seconds));
        return String.valueOf(Math.max(1, whole));
    }

    public String timeColor() {
        return config.getString("time-color", "&#FFB347");
    }

    public void notifyCooldown(Player player, double remaining) {
        long now = System.currentTimeMillis();
        Long last = lastNotifyAt.get(player.getUniqueId());
        if (last != null && now - last < 250L) {
            return;
        }
        lastNotifyAt.put(player.getUniqueId(), now);

        String timeColor = timeColor();
        String time = formatRemaining(remaining);
        String actionBar = config.getString("actionbar-message", "&cPlease slow down on commands");
        String chat = config.getString("chat-message", "&cPlease wait {time-color}{time}&c seconds to do this again.")
                .replace("{time-color}", timeColor)
                .replace("{time}", time);

        MessageUtil.send(player, actionBar, MessageDelivery.ACTIONBAR);
        MessageUtil.send(player, chat, MessageDelivery.CHAT);
        SoundUtil.play(player, config, "sound");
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

    private String storageKey(UUID uuid, String baseCommand) {
        if (config.getBoolean("shared-cooldown", false)) {
            return uuid + ":" + GLOBAL_KEY;
        }
        return uuid + ":" + normalize(baseCommand);
    }
}
