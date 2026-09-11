package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerLimboService;
import net.rarsmp.rarutils.service.ServerShutdownAnnounceService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerCommandEvent;

import java.util.Locale;

public final class ServerRestartListener implements Listener {

    private final RarUtils plugin;

    public ServerRestartListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onServerCommand(ServerCommandEvent event) {
        String command = event.getCommand().toLowerCase(Locale.ROOT).trim();
        String root = command.split("\\s+")[0];

        CrossServerLimboService limbo = plugin.getCrossServerLimboService();

        if (root.equals("restart") || root.equals("rip")) {
            if (limbo != null && limbo.isConfigured()) {
                limbo.markRestarting();
            }
            ServerShutdownAnnounceService.broadcastRestart(plugin);
            return;
        }

        if (root.equals("stop")) {
            if (limbo != null && limbo.isConfigured()) {
                limbo.clearRestarting();
            }
            ServerShutdownAnnounceService.broadcastStop(plugin);
        }
    }
}
