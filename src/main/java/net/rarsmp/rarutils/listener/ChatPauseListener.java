package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class ChatPauseListener implements Listener {

    private final RarUtils plugin;

    public ChatPauseListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChatHideForPaused(AsyncChatEvent event) {
        if (plugin.getChatPauseService() == null) {
            return;
        }
        event.viewers().removeIf(audience ->
                audience instanceof Player viewer && plugin.getChatPauseService().isPaused(viewer));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (plugin.getChatPauseService() == null || !plugin.getChatPauseService().pauseOnCommand()) {
            return;
        }
        plugin.getChatPauseService().pause(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getChatPauseService() != null) {
            plugin.getChatPauseService().clear(event.getPlayer().getUniqueId());
        }
    }
}
