package net.rarsmp.rarutils.util;

import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class TeleportMovement {

    private static final double HORIZONTAL_CANCEL_SQ = 0.01;

    private TeleportMovement() {
    }

    public static boolean isFalling(Player player) {
        return !player.isOnGround() && player.getVelocity().getY() < 0.0;
    }

    public static boolean hasHorizontalMoved(Location start, Location current) {
        if (start == null || current == null || start.getWorld() == null || current.getWorld() == null) {
            return false;
        }
        if (!start.getWorld().getName().equals(current.getWorld().getName())) {
            return true;
        }
        double dx = current.getX() - start.getX();
        double dz = current.getZ() - start.getZ();
        return (dx * dx + dz * dz) > HORIZONTAL_CANCEL_SQ;
    }

    public static boolean isOnlyVerticalOrLook(org.bukkit.event.player.PlayerMoveEvent event) {
        return event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ();
    }
}
