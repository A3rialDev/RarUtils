package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SfmodeService {

    private final RarUtils plugin;
    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    private Set<String> tabVisible = Set.of();

    public SfmodeService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration config = plugin.getSfmodeConfig();
        Set<String> visible = new HashSet<>();
        for (String command : config.getStringList("tab-visible")) {
            visible.add(normalize(command));
        }
        tabVisible = Set.copyOf(visible);
    }

    public boolean isActive(Player player) {
        return active.contains(player.getUniqueId());
    }

    public boolean toggle(Player player) {
        if (isActive(player)) {
            disable(player);
            return false;
        }
        enable(player);
        return true;
    }

    public void enable(Player player) {
        active.add(player.getUniqueId());
        sendStatus(player, true);
    }

    public void disable(Player player) {
        active.remove(player.getUniqueId());
        sendStatus(player, false);
    }

    public void remove(Player player) {
        active.remove(player.getUniqueId());
    }

    public boolean isVisibleCommand(String command) {
        return tabVisible.contains(normalize(command));
    }

    public boolean shouldShowInTab(String command) {
        String base = normalize(command);
        int colon = command.indexOf(':');
        if (colon > 0) {
            base = normalize(command.substring(colon + 1));
        }
        return tabVisible.contains(base);
    }

    private void sendStatus(Player player, boolean enabled) {
        FileConfiguration config = plugin.getSfmodeConfig();
        SoundUtil.play(player, config, "toggle");
        String key = enabled ? "messages.enabled" : "messages.disabled";
        ConfigurationSection section = config.getConfigurationSection(key);
        String prefix = config.getString("prefix", "&#FF5555&lSF MODE &#888888▶");
        String body = section != null
                ? section.getString("message", enabled
                ? "{prefix} &#FF5555Staff commands hidden from tab"
                : "{prefix} &#55FF55Staff commands visible in tab again")
                : (enabled
                ? "{prefix} &#FF5555Staff commands hidden from tab"
                : "{prefix} &#55FF55Staff commands visible in tab again");
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }

    private static String normalize(String command) {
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
}
