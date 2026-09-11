package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class PluginHiderService {

    private final RarUtils plugin;
    private final Set<String> hiddenLiterals = ConcurrentHashMap.newKeySet();
    private final Set<String> allowedLiterals = ConcurrentHashMap.newKeySet();
    private final Set<String> channelWhitelist = ConcurrentHashMap.newKeySet();
    private final Set<String> pluginNames = ConcurrentHashMap.newKeySet();
    private final Set<String> pluginChannels = ConcurrentHashMap.newKeySet();
    private final Set<String> hiddenChannelFragments = ConcurrentHashMap.newKeySet();
    private final Map<String, String> commandOwners = new ConcurrentHashMap<>();
    private volatile boolean channelWhitelistOnly;

    public PluginHiderService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        hiddenLiterals.clear();
        allowedLiterals.clear();
        channelWhitelist.clear();
        pluginNames.clear();
        pluginChannels.clear();
        hiddenChannelFragments.clear();
        commandOwners.clear();

        FileConfiguration config = plugin.getSecurityConfig();
        if (!config.getBoolean("plugin-hider.enabled", true)) {
            return;
        }

        channelWhitelistOnly = config.getBoolean("plugin-hider.channel-whitelist-only", true);

        for (String literal : config.getStringList("plugin-hider.hidden-commands")) {
            hiddenLiterals.add(normalize(literal));
        }
        for (String literal : config.getStringList("plugin-hider.allowed-commands")) {
            allowedLiterals.add(normalize(literal));
        }
        for (String channel : config.getStringList("plugin-hider.channel-whitelist")) {
            channelWhitelist.add(channel.toLowerCase(Locale.ROOT));
        }
        for (String fragment : config.getStringList("plugin-hider.hidden-channel-fragments")) {
            if (fragment != null && !fragment.isBlank()) {
                hiddenChannelFragments.add(fragment.toLowerCase(Locale.ROOT));
            }
        }

        for (Plugin loaded : Bukkit.getPluginManager().getPlugins()) {
            String pluginName = loaded.getName().toLowerCase(Locale.ROOT);
            pluginNames.add(pluginName);
            pluginNames.add(pluginName.replace("_", ""));
            pluginNames.add(pluginName.replace("-", ""));
            PluginDescriptionFile description = loaded.getDescription();
            if (description != null) {
                collectDescriptionChannels(description);
            }
        }

        for (Map.Entry<String, Command> entry : Bukkit.getCommandMap().getKnownCommands().entrySet()) {
            Command command = entry.getValue();
            if (!(command instanceof PluginCommand pluginCommand)) {
                continue;
            }
            String owner = pluginCommand.getPlugin().getName().toLowerCase(Locale.ROOT);
            commandOwners.put(normalize(entry.getKey()), owner);
            if (command.getName() != null) {
                commandOwners.put(normalize(command.getName()), owner);
            }
            List<String> aliases = command.getAliases();
            if (aliases != null) {
                for (String alias : aliases) {
                    commandOwners.put(normalize(alias), owner);
                }
            }
        }
    }

    private void collectDescriptionChannels(PluginDescriptionFile description) {
        try {
            Object channels = description.getClass().getMethod("getPluginChannels").invoke(description);
            if (channels instanceof Iterable<?> iterable) {
                for (Object channel : iterable) {
                    if (channel instanceof String string) {
                        registerPluginChannel(string);
                    }
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // Older API — plugin-name matching still hides most channels.
        }
    }

    private void registerPluginChannel(String channel) {
        if (channel == null || channel.isBlank()) {
            return;
        }
        String lower = channel.toLowerCase(Locale.ROOT);
        pluginChannels.add(lower);
        int colon = lower.indexOf(':');
        if (colon > 0) {
            pluginChannels.add(lower.substring(0, colon));
        }
    }

    public boolean isEnabled() {
        return plugin.getSecurityConfig().getBoolean("plugin-hider.enabled", true);
    }

    public boolean bypasses(Player player) {
        if (player == null) {
            return false;
        }
        if (SecurityUtil.bypasses(plugin, player)) {
            return true;
        }
        String permission = plugin.getSecurityConfig().getString(
                "plugin-hider.bypass-permission", "rarutils.security.bypass");
        return player.hasPermission(permission);
    }

    public boolean shouldShowCommand(Player player, String literal) {
        if (!isEnabled()) {
            return true;
        }
        if (player != null && bypasses(player)) {
            return true;
        }
        String name = normalize(literal);
        if (name.isEmpty()) {
            return true;
        }
        if (allowedLiterals.contains(name)) {
            return true;
        }
        if (hiddenLiterals.contains(name)) {
            return false;
        }
        String namespace = namespace(name);
        if (namespace != null && pluginNames.contains(namespace)) {
            return false;
        }
        if (pluginNames.contains(name)) {
            return false;
        }
        if (!plugin.getSecurityConfig().getBoolean("plugin-hider.hide-all-plugin-commands", true)) {
            return true;
        }
        return !commandOwners.containsKey(name);
    }

    public boolean shouldShowChannel(Player player, String channel) {
        if (!isEnabled()) {
            return true;
        }
        if (player != null && bypasses(player)) {
            return true;
        }
        if (channel == null || channel.isEmpty()) {
            return false;
        }
        String lower = channel.toLowerCase(Locale.ROOT);

        if (pluginChannels.contains(lower)) {
            return false;
        }

        int colon = lower.indexOf(':');
        String namespace = colon >= 0 ? lower.substring(0, colon) : lower;
        if (pluginNames.contains(namespace) || pluginChannels.contains(namespace)) {
            return false;
        }

        for (String fragment : hiddenChannelFragments) {
            if (lower.contains(fragment)) {
                return false;
            }
        }

        for (String pluginName : pluginNames) {
            if (lower.contains(pluginName)) {
                return false;
            }
        }

        if (channelWhitelistOnly) {
            for (String allowed : channelWhitelist) {
                if (matchesChannelPrefix(lower, allowed)) {
                    return true;
                }
            }
            return false;
        }

        for (String allowed : channelWhitelist) {
            if (matchesChannelPrefix(lower, allowed)) {
                return true;
            }
        }
        return true;
    }

    private static boolean matchesChannelPrefix(String channel, String allowed) {
        return channel.equals(allowed) || channel.startsWith(allowed + ":");
    }

    private static String namespace(String command) {
        int colon = command.indexOf(':');
        if (colon <= 0 || colon >= command.length() - 1) {
            return null;
        }
        return command.substring(0, colon);
    }

    public Set<String> hiddenLiterals() {
        return Set.copyOf(hiddenLiterals);
    }

    private static String normalize(String command) {
        if (command == null) {
            return "";
        }
        String normalized = command.toLowerCase(Locale.ROOT).trim();
        int colon = normalized.indexOf(':');
        if (colon >= 0 && colon < normalized.length() - 1) {
            normalized = normalized.substring(colon + 1);
        }
        return normalized;
    }
}
