package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerLimboService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class ServerShutdownAnnounceService {

    private ServerShutdownAnnounceService() {
    }

    public static void broadcastRestart(RarUtils plugin) {
        broadcast(plugin, restartMessageKey(plugin));
    }

    public static void broadcastStop(RarUtils plugin) {
        broadcast(plugin, restartMessageKey(plugin));
    }

    private static String restartMessageKey(RarUtils plugin) {
        CrossServerLimboService limbo = plugin.getCrossServerLimboService();
        if (limbo != null && limbo.isConfigured()) {
            return "restarting-return";
        }
        return "restarting";
    }

    private static void broadcast(RarUtils plugin, String messageKey) {
        FileConfiguration config = plugin.getCrossServerStatusConfig();
        if (config == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            MessageUtil.sendFeature(player, config, messageKey);
        }
    }
}
