package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;

public final class Debug {

    private Debug() {
    }

    public static void log(RarUtils plugin, String message) {
        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("[Debug] " + message);
        }
    }

    public static void verbose(RarUtils plugin, Player player, String message) {
        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("[Debug] " + message);
            return;
        }
        if (player != null
                && plugin.getDevSettingsService() != null
                && plugin.getDevSettingsService().isEnabled(player, "verbose-logging")) {
            plugin.getLogger().info("[Verbose:" + player.getName() + "] " + message);
        }
    }

    public static void command(RarUtils plugin, Player player, String message) {
        if (player != null
                && plugin.getDevSettingsService() != null
                && plugin.getDevSettingsService().isEnabled(player, "command-debug")) {
            plugin.getLogger().info("[CommandDebug:" + player.getName() + "] " + message);
        }
    }

    public static void feature(RarUtils plugin, Player player, String message) {
        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("[FeatureDebug] " + message);
            return;
        }
        if (player != null
                && plugin.getDevSettingsService() != null
                && plugin.getDevSettingsService().isEnabled(player, "feature-debug")) {
            plugin.getLogger().info("[FeatureDebug:" + player.getName() + "] " + message);
        }
    }
}
