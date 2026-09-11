package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.MapInitializeEvent;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.util.Locale;

public final class AntiSeedCrackListener implements Listener {

    private final RarUtils plugin;
    private final AntiSeedCrackService service;
    private final AntiSeedCrackMapRenderer mapRenderer;

    public AntiSeedCrackListener(RarUtils plugin, AntiSeedCrackService service) {
        this.plugin = plugin;
        this.service = service;
        this.mapRenderer = new AntiSeedCrackMapRenderer(service);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!service.enabled() || SecurityUtil.bypasses(plugin, event.getPlayer())) {
            return;
        }
        String base = baseCommand(event.getMessage());
        if (!service.isBlockedCommand(base)) {
            return;
        }
        event.setCancelled(true);
        MessageUtil.sendFeature(event.getPlayer(), plugin.getSecurityConfig(), "seedcrack-blocked");
        SoundUtil.play(event.getPlayer(), plugin.getSecurityConfig(), "seedcrack-blocked");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMapInitialize(MapInitializeEvent event) {
        if (!service.stripMapStructureMarkers()) {
            return;
        }
        MapView map = event.getMap();
        for (MapRenderer renderer : map.getRenderers()) {
            if (renderer instanceof AntiSeedCrackMapRenderer) {
                return;
            }
        }
        map.addRenderer(mapRenderer);
    }

    private static String baseCommand(String message) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String trimmed = message.startsWith("/") ? message.substring(1) : message;
        int space = trimmed.indexOf(' ');
        return (space < 0 ? trimmed : trimmed.substring(0, space)).toLowerCase(Locale.ROOT);
    }
}
