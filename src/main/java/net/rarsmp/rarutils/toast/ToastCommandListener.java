package net.rarsmp.rarutils.toast;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;

public final class ToastCommandListener implements Listener {

    private final ToastService service;

    public ToastCommandListener(ToastService service) {
        this.service = service;
    }

    // MONITOR + ignoreCancelled: commands blocked by the command blocker never award.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message.length() < 2 || message.charAt(0) != '/') {
            return;
        }
        String base = message.substring(1).split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        int colon = base.indexOf(':');
        if (colon >= 0) {
            base = base.substring(colon + 1);
        }
        service.handleCommand(event.getPlayer(), base);
    }
}
