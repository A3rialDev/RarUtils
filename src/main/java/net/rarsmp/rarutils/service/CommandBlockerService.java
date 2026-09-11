package net.rarsmp.rarutils.service;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class CommandBlockerService {

    private final RarUtils plugin;
    private FileConfiguration config;
    private Set<String> publicPlayerCommands = Set.of();
    private Set<String> publicPlayerPermissions = Set.of();

    public CommandBlockerService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/commands/commandblocker.yml");
        Set<String> publicCommands = new HashSet<>();
        for (String command : config.getStringList("always-allowed")) {
            publicCommands.add(normalize(command));
        }
        publicPlayerCommands = Set.copyOf(publicCommands);

        Set<String> publicPermissions = new HashSet<>();
        for (String permission : config.getStringList("player-permissions")) {
            if (permission != null && !permission.isBlank()) {
                publicPermissions.add(permission.toLowerCase(Locale.ROOT));
            }
        }
        publicPlayerPermissions = Set.copyOf(publicPermissions);
    }

    /** Commands every player may use (tab + execution); also skips Paper permission checks when registered. */
    public boolean isPublicPlayerCommand(String command) {
        return publicPlayerCommands.contains(normalize(command));
    }

    /** Permission nodes granted to all player-tier members regardless of LuckPerms negation. */
    public boolean isPublicPlayerPermission(String permissionNode) {
        if (permissionNode == null || permissionNode.isBlank()) {
            return false;
        }
        return publicPlayerPermissions.contains(permissionNode.toLowerCase(Locale.ROOT));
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

    public void sendUnknownCommandFeedback(Player player) {
        if (!isUnknownCommandEnabled()) {
            return;
        }
        ConfigurationSection section = config.getConfigurationSection("unknown-command");
        if (section == null) {
            return;
        }
        String prefix = section.getString("prefix", "&#E22F2F&lERROR &#888888▶");
        String body = section.getString("message", "{prefix} &#E22F2FSorry, this command doesn't exist");
        MessageDelivery delivery = MessageDelivery.fromConfig(section.getString("delivery", "CHAT"));
        String formatted = MessageUtil.format(TextUtil.normalizePrefix(prefix), body);
        Component line = TextUtil.parse(formatted);
        switch (delivery) {
            case CHAT -> player.sendMessage(line);
            case ACTIONBAR -> player.sendActionBar(line);
            case BOTH -> {
                player.sendMessage(line);
                player.sendActionBar(line);
            }
        }
        SoundUtil.play(player, section, "sound");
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
        boolean canUseStaffGroupCommands = canBypass(player)
                || player.hasPermission(config.getString("command-blocker.staff-command-permission", "rarutils.staff.commands"));
        Set<String> playerTierGroups = resolvePlayerTierGroups();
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
                if (!canUseStaffGroupCommands && !playerTierGroups.contains(groupName.toLowerCase(Locale.ROOT))) {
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

    private Set<String> resolvePlayerTierGroups() {
        Set<String> groups = new HashSet<>();
        for (String group : config.getStringList("command-blocker.player-tier-groups")) {
            if (group != null && !group.isBlank()) {
                groups.add(group.toLowerCase(Locale.ROOT));
            }
        }
        if (groups.isEmpty()) {
            groups.addAll(Set.of("default", "member", "vip", "media"));
        }
        return groups;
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
