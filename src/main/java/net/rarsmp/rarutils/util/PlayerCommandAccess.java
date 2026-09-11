package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.CommandBlockerService;
import org.bukkit.entity.Player;

public final class PlayerCommandAccess {

    private PlayerCommandAccess() {
    }

    /** Public player commands always work, even if LuckPerms negates the node after deop. */
    public static boolean canUse(Player player, RarUtils plugin, String permissionNode, String commandLabel) {
        if (isPublicAccess(plugin, permissionNode, commandLabel)) {
            return true;
        }
        return permissionNode == null || permissionNode.isBlank() || player.hasPermission(permissionNode);
    }

    public static boolean canUse(Player player, RarUtils plugin, String permissionNode) {
        return canUse(player, plugin, permissionNode, null);
    }

    private static boolean isPublicAccess(RarUtils plugin, String permissionNode, String commandLabel) {
        CommandBlockerService blocker = plugin.getCommandBlockerService();
        if (blocker == null) {
            return false;
        }
        if (commandLabel != null && !commandLabel.isBlank() && blocker.isPublicPlayerCommand(commandLabel)) {
            return true;
        }
        return permissionNode != null && blocker.isPublicPlayerPermission(permissionNode);
    }
}
