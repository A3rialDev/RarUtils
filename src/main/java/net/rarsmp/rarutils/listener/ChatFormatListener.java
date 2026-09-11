package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chat.ChatFormatService;
import net.rarsmp.rarutils.chat.StaffChatMode;
import net.rarsmp.rarutils.service.StaffChatService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public final class ChatFormatListener implements Listener {

    private final RarUtils plugin;
    private final ChatFormatService chatFormatService;

    public ChatFormatListener(RarUtils plugin) {
        this.plugin = plugin;
        this.chatFormatService = new ChatFormatService(plugin);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!plugin.getChatConfig().getBoolean("enabled", true)) {
            return;
        }
        StaffChatService staffChat = plugin.getStaffChatService();
        if (staffChat != null && staffChat.getMode(event.getPlayer()) != StaffChatMode.NONE) {
            return;
        }

        event.renderer((source, sourceDisplayName, message, viewer) -> {
            if (viewer instanceof Player viewerPlayer) {
                return chatFormatService.render(source, message, viewerPlayer);
            }
            return chatFormatService.render(source, message, null);
        });
    }
}
