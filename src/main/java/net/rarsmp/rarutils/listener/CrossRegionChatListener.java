package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.StaffChatService;
import net.rarsmp.rarutils.chat.StaffChatMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public final class CrossRegionChatListener implements Listener {

    private final RarUtils plugin;

    public CrossRegionChatListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChatViewers(AsyncChatEvent event) {
        event.viewers().removeIf(audience -> {
            if (!(audience instanceof Player viewer)) {
                return false;
            }
            return plugin.getPlayerSettingsService().isEnabled(viewer, "hide-chat");
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChatPublish(AsyncChatEvent event) {
        if (plugin.getCrossRegionChatService() == null || !plugin.getCrossRegionChatService().isEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        StaffChatService staffChat = plugin.getStaffChatService();
        if (staffChat != null && staffChat.getMode(player) != StaffChatMode.NONE) {
            return;
        }

        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        if (plain.isBlank()) {
            return;
        }
        plugin.getCrossRegionChatService().publish(player, plain);
    }
}
