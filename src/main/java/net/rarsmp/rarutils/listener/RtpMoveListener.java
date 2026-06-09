package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.service.RtpTeleportService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

public final class RtpMoveListener implements Listener {

    private final RtpTeleportService teleportService;

    public RtpMoveListener(RtpTeleportService teleportService) {
        this.teleportService = teleportService;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }
        Player player = event.getPlayer();
        teleportService.handleMove(player, event.getTo());
    }
}
