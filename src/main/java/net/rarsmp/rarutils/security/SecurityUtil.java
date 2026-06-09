package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;

public final class SecurityUtil {

    public static final String DEV_BYPASS_SETTING = "security-bypass";

    private SecurityUtil() {
    }

    public static boolean bypasses(RarUtils plugin, Player player) {
        if (player == null) {
            return false;
        }
        if (plugin.getDevSettingsService() != null && player.hasPermission("rarutils.devsettings")) {
            return plugin.getDevSettingsService().isEnabled(player, DEV_BYPASS_SETTING);
        }
        return player.hasPermission(bypassPermission(plugin));
    }

    private static String bypassPermission(RarUtils plugin) {
        if (plugin.getSecurityConfig() == null) {
            return "rarutils.security.bypass";
        }
        return plugin.getSecurityConfig().getString("bypass-permission", "rarutils.security.bypass");
    }
}
