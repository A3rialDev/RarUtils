package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.SfmodeService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.TabCompleteEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SfmodeListener implements Listener {

    private final RarUtils plugin;

    public SfmodeListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandSend(PlayerCommandSendEvent event) {
        SfmodeService service = plugin.getSfmodeService();
        if (service == null || !service.isActive(event.getPlayer())) {
            return;
        }

        List<String> remove = new ArrayList<>();
        for (String command : event.getCommands()) {
            if (!service.shouldShowInTab(command)) {
                remove.add(command);
            }
        }
        event.getCommands().removeAll(remove);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTabComplete(TabCompleteEvent event) {
        SfmodeService service = plugin.getSfmodeService();
        if (service == null || !(event.getSender() instanceof Player player) || !service.isActive(player)) {
            return;
        }

        String buffer = event.getBuffer();
        if (buffer == null || !buffer.startsWith("/")) {
            return;
        }

        String base = baseCommand(buffer);
        if (!service.isVisibleCommand(base)) {
            event.getCompletions().clear();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        SfmodeService service = plugin.getSfmodeService();
        if (service != null) {
            service.remove(event.getPlayer());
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
