package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.service.SpawnTeleportService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

public final class SpawnMoveListener implements Listener {

    private final SpawnTeleportService teleportService;

    public SpawnMoveListener(SpawnTeleportService teleportService) {
        this.teleportService = teleportService;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        teleportService.handleMove(player, event.getTo());
    }
}
