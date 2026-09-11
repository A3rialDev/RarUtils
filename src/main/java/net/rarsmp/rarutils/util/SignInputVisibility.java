package net.rarsmp.rarutils.util;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

/**
 * Hides temporary sign-input blocks from all clients while the sign editor UI is open.
 */
public final class SignInputVisibility {

    private static final BlockData AIR = Material.AIR.createBlockData();

    private SignInputVisibility() {
    }

    public static void hidePhysicalSign(Location signLocation) {
        if (signLocation == null || signLocation.getWorld() == null) {
            return;
        }
        for (Player online : signLocation.getWorld().getPlayers()) {
            online.sendBlockChange(signLocation, AIR);
        }
    }
}
