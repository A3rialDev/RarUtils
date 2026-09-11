package net.rarsmp.rarutils.crossserver;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ServerAccess {

    public static final String SERVER_PERMISSION = "rarutils.server";
    public static final String SERVER_MOVE_PERMISSION = "rarutils.servermove";

    private ServerAccess() {
    }

    public static boolean canUseServer(CommandSender sender) {
        return sender.isOp() || sender.hasPermission(SERVER_PERMISSION);
    }

    public static boolean canMovePlayers(CommandSender sender) {
        return sender.isOp() || sender.hasPermission(SERVER_MOVE_PERMISSION);
    }

    public static boolean isPrivilegedServerCommand(String base) {
        return "server".equals(base) || "serv3r".equals(base) || "servermove".equals(base);
    }

    public static boolean shouldHideFromTab(Player player, String base) {
        if (!isPrivilegedServerCommand(base)) {
            return false;
        }
        if ("servermove".equals(base)) {
            return !canMovePlayers(player);
        }
        return !canUseServer(player);
    }
}
