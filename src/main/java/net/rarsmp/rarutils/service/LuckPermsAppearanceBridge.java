package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.integration.NameTagHandle;
import net.rarsmp.rarutils.nametag.NameTagService;
import net.rarsmp.rarutils.tab.TabService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Refreshes tab list names and nametags when LuckPerms rank/meta changes,
 * so players do not need to rejoin to see updates.
 */
public final class LuckPermsAppearanceBridge implements Listener {

    private final RarUtils plugin;
    private boolean subscribed;
    private boolean lateLoadListenerRegistered;

    public LuckPermsAppearanceBridge(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        subscribeIfReady();
        if (!subscribed && !lateLoadListenerRegistered) {
            plugin.getServer().getPluginManager().registerEvents(this, plugin);
            lateLoadListenerRegistered = true;
        }
    }

    public void disable() {
        if (lateLoadListenerRegistered) {
            HandlerList.unregisterAll(this);
            lateLoadListenerRegistered = false;
        }
        subscribed = false;
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if ("LuckPerms".equals(event.getPlugin().getName())) {
            subscribeIfReady();
        }
    }

    private void subscribeIfReady() {
        if (subscribed || !LuckPermsHook.isAvailable()) {
            return;
        }
        LuckPermsHook.subscribeUserUpdates(plugin, this::onUserUpdated);
        subscribed = true;
        plugin.getLogger().info("LuckPerms appearance refresh enabled (instant tab + nametag on rank change).");
    }

    private void onUserUpdated(UUID uuid) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                return;
            }
            try {
                TabService tab = plugin.getTabService();
                if (tab != null) {
                    tab.refreshPlayerAppearance(player);
                }
                NameTagHandle handle = plugin.getNameTagService();
                if (handle instanceof NameTagService nameTagService) {
                    nameTagService.refreshAppearance(player);
                }
            } catch (Throwable ex) {
                plugin.getLogger().log(Level.WARNING,
                        "Could not refresh tab/nametag after LuckPerms update for " + uuid, ex);
            }
        });
    }
}
