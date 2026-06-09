package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import net.rarsmp.rarutils.util.TabListUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VanishService {

    private final RarUtils plugin;
    private final Set<UUID> vanished = ConcurrentHashMap.newKeySet();

    public VanishService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isVanished(Player player) {
        return vanished.contains(player.getUniqueId());
    }

    public boolean isVanished(UUID uuid) {
        return vanished.contains(uuid);
    }

    public boolean toggle(Player player) {
        if (isVanished(player)) {
            unvanish(player);
            return false;
        }
        vanish(player);
        return true;
    }

    public void vanish(Player player) {
        vanished.add(player.getUniqueId());
        applyVanish(player);
        broadcastFakeQuit(player);
        sendStatusMessage(player, true);
    }

    public void unvanish(Player player) {
        vanished.remove(player.getUniqueId());
        removeVanish(player);
        broadcastFakeJoin(player);
        sendStatusMessage(player, false);
    }

    public void removeSilently(Player player) {
        vanished.remove(player.getUniqueId());
    }

    public void handleJoin(Player joined) {
        if (isVanished(joined)) {
            applyVanish(joined);
            return;
        }
        for (UUID uuid : vanished) {
            Player hidden = Bukkit.getPlayer(uuid);
            if (hidden == null || hidden.equals(joined)) {
                continue;
            }
            updateVisibility(joined, hidden);
        }
    }

    public boolean canSee(Player viewer) {
        FileConfiguration config = plugin.getVanishConfig();
        String permission = config.getString("see-permission", "rarutils.vanish.see");
        if (!viewer.hasPermission(permission)) {
            return false;
        }
        if (plugin.getFeatureManager().isEnabled("staffsettings") && plugin.getStaffSettingsService() != null) {
            return plugin.getStaffSettingsService().canSeeVanished(viewer);
        }
        return true;
    }

    public void refreshViewer(Player viewer) {
        for (UUID uuid : vanished) {
            Player hidden = Bukkit.getPlayer(uuid);
            if (hidden != null && !hidden.equals(viewer)) {
                updateVisibility(viewer, hidden);
            }
        }
    }

    private void applyVanish(Player player) {
        player.setCollidable(false);
        TabListUtil.setListed(player, false);

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(player)) {
                continue;
            }
            updateVisibility(online, player);
        }
    }

    private void removeVanish(Player player) {
        player.setCollidable(true);
        TabListUtil.setListed(player, true);

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(player)) {
                online.showPlayer(plugin, player);
            }
        }
    }

    private void updateVisibility(Player viewer, Player target) {
        if (canSee(viewer)) {
            viewer.showPlayer(plugin, target);
            return;
        }
        viewer.hidePlayer(plugin, target);
    }

    private void broadcastFakeQuit(Player player) {
        broadcastFake(player, "fake-messages.quit", "&e{player} left the game");
    }

    private void broadcastFakeJoin(Player player) {
        broadcastFake(player, "fake-messages.join", "&e{player} joined the game");
    }

    private void broadcastFake(Player player, String path, String fallback) {
        FileConfiguration config = plugin.getVanishConfig();
        String raw = config.getString(path, fallback).replace("{player}", player.getName());
        var message = TextUtil.parse(raw);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(player)) {
                online.sendMessage(message);
            }
        }
    }

    private void sendStatusMessage(Player player, boolean enabled) {
        FileConfiguration config = plugin.getVanishConfig();
        String key = enabled ? "messages.enabled" : "messages.disabled";
        ConfigurationSection section = config.getConfigurationSection(key);
        String prefix = config.getString("prefix", "&#9146ff&lVANISH &#888888▶");
        String body = section != null
                ? section.getString("message", enabled ? "{prefix} &aYou are now in vanish" : "{prefix} &cYou are no longer in vanish")
                : (enabled ? "{prefix} &aYou are now in vanish" : "{prefix} &cYou are no longer in vanish");
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }
}
