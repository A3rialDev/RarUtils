package net.rarsmp.rareventsproxy;

import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;

/** On the Events server the event's own countdown owns the action bar. */
public final class Quiet {
    private Quiet() {
    }

    public static void bar(Player player, Component text) {
        if (!player.getCurrentServer().map(c -> c.getServerInfo().getName().equalsIgnoreCase("events")).orElse(false))
            player.sendActionBar(text);
    }
}
