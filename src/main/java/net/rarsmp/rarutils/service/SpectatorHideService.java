package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TabListUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpectatorHideService implements Listener {

    private final RarUtils plugin;
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();

    public SpectatorHideService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isHidden(Player player) {
        return hidden.contains(player.getUniqueId());
    }

    public boolean isHidden(UUID uuid) {
        return hidden.contains(uuid);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        handleJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        GameMode previous = player.getGameMode();
        GameMode next = event.getNewGameMode();
        if (previous == next) {
            return;
        }
        handleChange(player, previous, next);
    }

    public void handleJoin(Player player) {
        if (player.getGameMode() == GameMode.SPECTATOR && shouldHideInSpectator(player)) {
            applyHide(player, false);
            return;
        }
        for (UUID uuid : hidden) {
            Player hiddenPlayer = Bukkit.getPlayer(uuid);
            if (hiddenPlayer != null && !hiddenPlayer.equals(player)) {
                updateVisibility(player, hiddenPlayer);
            }
        }
    }

    public void handleChange(Player player, GameMode previous, GameMode next) {
        if (next == GameMode.SPECTATOR && shouldHideInSpectator(player)) {
            applyHide(player, true);
            return;
        }
        if (previous == GameMode.SPECTATOR && hidden.contains(player.getUniqueId())) {
            removeHide(player, true);
        }
    }

    private boolean shouldHideInSpectator(Player player) {
        GamemodeAccessService access = plugin.getGamemodeAccessService();
        if (access != null && access.canUseSpectator(player)) {
            return true;
        }
        return player.hasPermission("rarutils.gamemode");
    }

    private void applyHide(Player player, boolean notify) {
        boolean alreadyHidden = !hidden.add(player.getUniqueId());
        player.setCollidable(false);
        TabListUtil.setListed(player, false);

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(player)) {
                updateVisibility(online, player);
            }
        }

        if (notify && !alreadyHidden) {
            sendVanishStyleMessage(player, true);
        }
    }

    private void removeHide(Player player, boolean notify) {
        if (!hidden.remove(player.getUniqueId())) {
            return;
        }

        VanishService vanish = plugin.getVanishService();
        if (vanish != null && vanish.isVanished(player)) {
            return;
        }

        player.setCollidable(true);
        TabListUtil.setListed(player, true);

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(player)) {
                online.showPlayer(plugin, player);
            }
        }

        if (notify) {
            sendVanishStyleMessage(player, false);
        }
    }

    private void updateVisibility(Player viewer, Player target) {
        if (canSee(viewer)) {
            viewer.showPlayer(plugin, target);
            return;
        }
        viewer.hidePlayer(plugin, target);
    }

    private boolean canSee(Player viewer) {
        VanishService vanish = plugin.getVanishService();
        if (vanish != null) {
            return vanish.canSee(viewer);
        }
        return viewer.hasPermission("rarutils.vanish.see");
    }

    private void sendVanishStyleMessage(Player player, boolean enabled) {
        FileConfiguration config = plugin.getVanishConfig();
        String key = enabled ? "messages.enabled" : "messages.disabled";
        ConfigurationSection section = config.getConfigurationSection(key);
        String prefix = config.getString("prefix", "&#9146ff&lVANISH &#888888▶");
        String body = section != null
                ? section.getString("message", enabled
                ? "{prefix} &aYou are now in vanish"
                : "{prefix} &cYou are no longer in vanish")
                : (enabled
                ? "{prefix} &aYou are now in vanish"
                : "{prefix} &cYou are no longer in vanish");
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
    }
}
