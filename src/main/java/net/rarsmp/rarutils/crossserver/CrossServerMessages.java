package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.entity.Player;

public final class CrossServerMessages {

    private static final String PREFIX = "&#ff8800&lNETWORK &#888888▶";

    private CrossServerMessages() {
    }

    public static void sendTransferring(Player player, String serverDisplay) {
        MessageUtil.sendPrefixed(
                player,
                PREFIX,
                "&#AAAAAATransferring to &#ffffff" + serverDisplay + "&#AAAAAA...",
                MessageDelivery.ACTIONBAR);
    }

    public static void sendJoinedServer(Player player, String serverDisplay) {
        MessageUtil.sendPrefixed(
                player,
                PREFIX,
                "&#ff8800YOU joined the &#ffffff" + serverDisplay + " &#ff8800server",
                MessageDelivery.ACTIONBAR);
    }

    public static void sendBorderBlocked(Player player) {
        MessageUtil.sendPrefixed(
                player,
                PREFIX,
                "&#FF5555Cross-server is not configured. You cannot leave this area.",
                MessageDelivery.ACTIONBAR);
    }

    public static void sendBorderNoLink(Player player) {
        MessageUtil.sendPrefixed(
                player,
                PREFIX,
                "&#FF5555There is no linked server in this direction.",
                MessageDelivery.ACTIONBAR);
    }
}
