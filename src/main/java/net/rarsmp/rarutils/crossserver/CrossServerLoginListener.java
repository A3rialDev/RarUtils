package net.rarsmp.rarutils.crossserver;

import io.papermc.paper.connection.PlayerLoginConnection;
import io.papermc.paper.event.connection.PlayerConnectionValidateLoginEvent;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.UUID;

public final class CrossServerLoginListener implements Listener {

    private final RarUtils plugin;

    public CrossServerLoginListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onValidateLogin(PlayerConnectionValidateLoginEvent event) {
        if (!plugin.getDatabaseService().isCrossServerEnabled()) {
            return;
        }
        CrossServerSessionService sessions = plugin.getCrossServerSessionService();
        if (sessions == null) {
            return;
        }
        if (!(event.getConnection() instanceof PlayerLoginConnection login)) {
            return;
        }

        UUID uuid = login.getAuthenticatedProfile().getId();
        if (uuid == null) {
            return;
        }

        String currentServer = resolveServerName();
        if (currentServer == null || currentServer.isBlank()) {
            return;
        }

        if (event.getConnection().isTransferred()
                && !sessions.isLegitimateIncoming(uuid, currentServer)) {
            event.kickMessage(CrossServerKickMessages.illegalTransferPacket());
            return;
        }

        if (sessions.shouldBlockDuplicateLogin(uuid, currentServer)) {
            event.kickMessage(CrossServerKickMessages.alreadyOnline());
        }
    }

    private String resolveServerName() {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer != null) {
            String name = crossServer.currentServerName();
            if (name != null && !name.isBlank()) {
                return name.trim();
            }
        }
        return plugin.getDatabaseService().getServerName();
    }
}
