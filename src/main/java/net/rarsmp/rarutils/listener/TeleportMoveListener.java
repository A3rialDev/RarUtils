package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TeleportMovement;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

public final class TeleportMoveListener implements Listener {

    private final RarUtils plugin;

    public TeleportMoveListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (TeleportMovement.isOnlyVerticalOrLook(event)) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.getRtpTeleportService() != null) {
            plugin.getRtpTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getSpawnTeleportService() != null) {
            plugin.getSpawnTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getWarpTeleportService() != null) {
            plugin.getWarpTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getHomeTeleportService() != null) {
            plugin.getHomeTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getTpaTeleportService() != null) {
            plugin.getTpaTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getAfkTeleportService() != null) {
            plugin.getAfkTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getTeamTeleportService() != null) {
            plugin.getTeamTeleportService().handleMove(player, event.getTo());
        }
        if (plugin.getPortalZoneTeleportService() != null) {
            plugin.getPortalZoneTeleportService().handleMove(player, event.getTo());
        }
    }
}
