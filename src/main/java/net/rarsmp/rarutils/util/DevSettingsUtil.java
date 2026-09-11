package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;

public final class DevSettingsUtil {

    public static final String TELEPORT_BYPASS_SETTING = "teleport-bypass";

    private DevSettingsUtil() {
    }

    public static boolean bypassesTeleportCountdown(RarUtils plugin, Player player) {
        if (plugin.getAdminSettingsService() != null
                && plugin.getAdminSettingsService().bypassesTeleport(player)) {
            return true;
        }
        return plugin.getDevSettingsService() != null
                && player.hasPermission("rarutils.devsettings")
                && plugin.getDevSettingsService().isEnabled(player, TELEPORT_BYPASS_SETTING);
    }
}
