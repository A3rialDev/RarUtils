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
        if (player.isOp()) {
            return true;
        }
        if (player.hasPermission("rarutils.devsettings")) {
            return true;
        }
        if (plugin.getDevSettingsService() != null
                && plugin.getDevSettingsService().isEnabled(player, DEV_BYPASS_SETTING)) {
            return true;
        }
        return player.hasPermission(bypassPermission(plugin));
    }

    /** OP does not bypass unless anti-xray.bypass-for-ops is enabled in security.yml. */
    public static boolean bypassesObfuscation(RarUtils plugin, Player player) {
        if (player == null) {
            return false;
        }
        if (plugin.getSecurityConfig() != null
                && plugin.getSecurityConfig().getBoolean("anti-xray.bypass-for-ops", false)
                && player.isOp()) {
            return true;
        }
        if (player.hasPermission("rarutils.devsettings")) {
            return true;
        }
        if (plugin.getDevSettingsService() != null
                && plugin.getDevSettingsService().isEnabled(player, DEV_BYPASS_SETTING)) {
            return true;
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
