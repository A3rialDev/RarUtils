package net.rarsmp.rarutils.security;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.server.TabCompleteEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public final class PluginHiderListener implements Listener {

    private final PluginHiderService service;

    public PluginHiderListener(PluginHiderService service) {
        this.service = service;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (service.bypasses(player)) {
            return;
        }
        String base = baseCommand(event.getMessage());
        if (!service.shouldShowCommand(player, base)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandSend(PlayerCommandSendEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (service.bypasses(player)) {
            return;
        }
        List<String> remove = new ArrayList<>();
        for (String command : event.getCommands()) {
            if (!service.shouldShowCommand(player, command)) {
                remove.add(command);
                continue;
            }
            int colon = command.indexOf(':');
            if (colon > 0 && !service.shouldShowCommand(player, command.substring(colon + 1))) {
                remove.add(command);
            }
        }
        event.getCommands().removeAll(remove);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTabComplete(TabCompleteEvent event) {
        if (!service.isEnabled() || !(event.getSender() instanceof Player player)) {
            return;
        }
        if (service.bypasses(player)) {
            return;
        }
        String buffer = event.getBuffer();
        if (buffer == null || !buffer.startsWith("/")) {
            return;
        }
        String base = baseCommand(buffer);
        if (!service.shouldShowCommand(player, base)) {
            event.setCancelled(true);
            return;
        }
        Iterator<String> iterator = event.getCompletions().iterator();
        while (iterator.hasNext()) {
            String completion = iterator.next();
            if (!service.shouldShowCommand(player, completion)) {
                iterator.remove();
            }
        }
    }

    private static String baseCommand(String line) {
        String trimmed = line.trim();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        int space = trimmed.indexOf(' ');
        if (space >= 0) {
            trimmed = trimmed.substring(0, space);
        }
        int colon = trimmed.indexOf(':');
        if (colon >= 0 && colon < trimmed.length() - 1) {
            trimmed = trimmed.substring(colon + 1);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
