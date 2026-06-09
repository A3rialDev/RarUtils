package net.rarsmp.rarutils.util;

import org.bukkit.entity.Player;

public final class TabListUtil {

    private TabListUtil() {
    }

    public static void setListed(Player player, boolean listed) {
        try {
            player.getClass().getMethod("setListed", boolean.class).invoke(player, listed);
        } catch (ReflectiveOperationException ignored) {
        }
    }
}
