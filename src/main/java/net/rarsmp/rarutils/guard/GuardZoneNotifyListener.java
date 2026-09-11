package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class GuardZoneNotifyListener implements Listener {

    private final RarUtils plugin;

    public GuardZoneNotifyListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        checkTransition(event.getPlayer(), event.getFrom(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        checkTransition(event.getPlayer(), event.getFrom(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (isGuarded(player.getLocation())) {
            notify(player, "zone-enter");
        }
    }

    private void checkTransition(Player player, Location from, Location to) {
        if (from == null || to == null) {
            return;
        }
        boolean wasGuarded = isGuarded(from);
        boolean nowGuarded = isGuarded(to);
        if (wasGuarded == nowGuarded) {
            return;
        }
        if (nowGuarded && !shouldNotifyEnter(to)) {
            return;
        }
        if (!nowGuarded && !shouldNotifyLeave(from)) {
            return;
        }
        notify(player, nowGuarded ? "zone-enter" : "zone-leave");
    }

    private boolean shouldNotifyEnter(org.bukkit.Location location) {
        GuardService guard = plugin.getGuardService();
        return guard != null && guard.shouldNotifyZone(location, true);
    }

    private boolean shouldNotifyLeave(org.bukkit.Location location) {
        GuardService guard = plugin.getGuardService();
        return guard != null && guard.shouldNotifyLeave(location);
    }

    private boolean isGuarded(Location location) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return false;
        }
        GuardRegion region = guard.regionAt(location);
        return region != null && guard.settings(region.id()).zoneNotify();
    }

    private void notify(Player player, String messageKey) {
        FileConfiguration config = plugin.getGuardConfig();
        if (config == null || !config.getBoolean("zone-notify.enabled", true)) {
            return;
        }
        ConfigurationSection section = config.getConfigurationSection("messages." + messageKey);
        if (section == null) {
            return;
        }
        String body = section.getString("message", "");
        if (body.isEmpty()) {
            return;
        }
        MessageDelivery delivery = MessageDelivery.fromConfig(section.getString("delivery", "ACTIONBAR"));
        MessageUtil.sendPrefixed(player, zonePrefix(config), body, delivery);
        playZoneSound(player, config);
    }

    /** Same format as all feature prefixes: {@code &#FF0000&lWARNING &#888888▶} */
    private static String zonePrefix(FileConfiguration config) {
        String prefix = config.getString("zone-notify.prefix", "&#FF0000&lWARNING");
        if (prefix == null || prefix.isBlank()) {
            prefix = "&#FF0000&lWARNING";
        }
        prefix = prefix.trim();
        if (!prefix.contains("▶")) {
            prefix = prefix + " " + TextUtil.PREFIX_TRIANGLE;
        }
        return TextUtil.normalizePrefix(prefix);
    }

    private void playZoneSound(Player player, FileConfiguration config) {
        ConfigurationSection sound = config.getConfigurationSection("zone-notify.sound");
        if (sound != null && !sound.getBoolean("enabled", true)) {
            return;
        }
        String typeName = sound != null ? sound.getString("type", "BLOCK_NOTE_BLOCK_PLING") : "BLOCK_NOTE_BLOCK_PLING";
        Sound soundType;
        try {
            soundType = Sound.valueOf(typeName.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            soundType = Sound.BLOCK_NOTE_BLOCK_PLING;
        }
        float volume = (float) (sound != null ? sound.getDouble("volume", 0.85) : 0.85);
        float pitch = (float) (sound != null ? sound.getDouble("pitch", 1.25) : 1.25);
        player.playSound(player.getLocation(), soundType, volume, pitch);
    }
}
