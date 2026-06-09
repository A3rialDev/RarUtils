package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class CommandBlockerService {

    private final RarUtils plugin;
    private FileConfiguration config;

    public CommandBlockerService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/commands/commandblocker.yml");
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean isUnknownCommandEnabled() {
        return config.getBoolean("unknown-command.enabled", true);
    }

    public boolean isBlockerEnabled() {
        return config.getBoolean("command-blocker.enabled", true);
    }

    public boolean canBypass(Player player) {
        return player.hasPermission(config.getString("command-blocker.bypass-permission", "rarutils.commandblocker.bypass"));
    }

    public boolean isAllowed(Player player, String commandLine) {
        if (canBypass(player)) {
            return true;
        }

        String base = baseCommand(commandLine);
        if (!commandExists(base)) {
            return true;
        }

        AllowedCommands allowed = resolveAllowed(player);
        if (allowed.allowAll()) {
            return true;
        }

        return allowed.commands().contains(base);
    }

    public boolean commandExists(String base) {
        if (base.isBlank()) {
            return false;
        }
        var known = Bukkit.getCommandMap().getKnownCommands();
        return known.containsKey(base)
                || known.containsKey("minecraft:" + base)
                || known.containsKey("bukkit:" + base)
                || known.containsKey("paper:" + base)
                || known.containsKey("rarutils:" + base);
    }

    public boolean isUnknownCommand(String base) {
        if (base.isBlank()) {
            return true;
        }
        if (commandExists(base)) {
            return false;
        }
        var known = Bukkit.getCommandMap().getKnownCommands();
        for (String key : known.keySet()) {
            if (displayCommand(key).equals(base)) {
                return false;
            }
        }
        return true;
    }

    public String displayCommand(String command) {
        return normalize(command);
    }

    public AllowedCommands resolveAllowed(Player player) {
        Set<String> allowed = new HashSet<>();
        for (String command : config.getStringList("always-allowed")) {
            allowed.add(normalize(command));
        }

        boolean allowAll = false;
        var groupsSection = config.getConfigurationSection("groups");
        if (groupsSection != null) {
            Set<String> playerGroups = new HashSet<>();
            for (String group : LuckPermsHook.getGroups(player)) {
                playerGroups.add(group.toLowerCase(Locale.ROOT));
            }
            for (String groupName : groupsSection.getKeys(false)) {
                if (!playerGroups.contains(groupName.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                List<String> commands = config.getStringList("groups." + groupName + ".commands");
                for (String command : commands) {
                    if ("*".equals(command)) {
                        allowAll = true;
                    } else {
                        allowed.add(normalize(command));
                    }
                }
            }
        }

        return new AllowedCommands(allowAll, allowed);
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

    public record AllowedCommands(boolean allowAll, Set<String> commands) {
    }
}
