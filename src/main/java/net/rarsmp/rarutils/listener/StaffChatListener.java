package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chat.StaffChatMode;
import net.rarsmp.rarutils.service.StaffChatService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class StaffChatListener implements Listener {

    private final RarUtils plugin;
    private final StaffChatService staffChatService;

    public StaffChatListener(RarUtils plugin) {
        this.plugin = plugin;
        this.staffChatService = plugin.getStaffChatService();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        StaffChatMode mode = staffChatService.getMode(player);
        if (mode == StaffChatMode.NONE) {
            return;
        }

        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        if (plain.isBlank()) {
            return;
        }

        event.setCancelled(true);
        staffChatService.sendChannelMessage(player, mode, plain);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        staffChatService.clear(event.getPlayer());
    }
}
