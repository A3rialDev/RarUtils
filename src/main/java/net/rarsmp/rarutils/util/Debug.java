package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.DevSettingsService;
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
        sendDevDebug(plugin, player, "verbose-logging", "Verbose", message);
    }

    public static void command(RarUtils plugin, Player player, String message) {
        sendDevDebug(plugin, player, "command-debug", "Command", message);
    }

    public static void feature(RarUtils plugin, Player player, String message) {
        sendDevDebug(plugin, player, "feature-debug", "Feature", message);
    }

    private static void sendDevDebug(RarUtils plugin, Player player, String settingKey, String label, String message) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!player.hasPermission("rarutils.devsettings")) {
            return;
        }
        DevSettingsService devSettings = plugin.getDevSettingsService();
        if (devSettings == null || !devSettings.isEnabled(player, settingKey)) {
            return;
        }
        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("[" + label + ":" + player.getName() + "] " + message);
        }
        String prefix = plugin.getDevSettingsConfig().getString("prefix", "&#a855f7&lDEV &#888888▶");
        player.sendMessage(TextUtil.parse(prefix + " &#888888[" + label + "] &#AAAAAA" + message));
    }
}
