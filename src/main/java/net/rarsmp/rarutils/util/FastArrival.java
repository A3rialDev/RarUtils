package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Temporarily shrinks a player's (send) view distance around a teleport or
 * server-switch arrival so the client needs only a few chunks to dismiss
 * "Loading Terrain", then restores the server default a few seconds later.
 */
public final class FastArrival {

    // Short: the squeezed view distance is what dismisses "Loading Terrain",
    // but staring at a 1-chunk world reads as "still loading" — restore fast
    // and let the preloaded, pinned area stream right back in.
    private static final long RESTORE_DELAY_TICKS = 20L;

    private FastArrival() {
    }

    public static void squeeze(RarUtils plugin, Player player) {
        if (!plugin.getRtpConfig().getBoolean("cross-server.fast-view-distance", true)) {
            return;
        }
        try {
            player.setViewDistance(1);
            player.setSendViewDistance(1);
        } catch (Throwable ignored) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            try {
                int serverView = Bukkit.getViewDistance();
                int serverSimulation = Bukkit.getServer().getSimulationDistance();
                player.setViewDistance(serverView);
                player.setSendViewDistance(serverView);
                player.setSimulationDistance(serverSimulation);
            } catch (Throwable ignored) {
            }
        }, RESTORE_DELAY_TICKS);
    }
}
