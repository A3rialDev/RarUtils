package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.ChatFilterService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Optional;

public final class ChatFilterListener implements Listener {

    private final RarUtils plugin;
    private final ChatFilterService chatFilterService;

    public ChatFilterListener(RarUtils plugin) {
        this.plugin = plugin;
        this.chatFilterService = plugin.getChatFilterService();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();

        if (plugin.getMuteEnforcementService() != null && !plugin.bypassesMutes(player)
                && plugin.getMuteEnforcementService().isChatMuted(player)) {
            event.setCancelled(true);
            plugin.getServer().getScheduler().runTask(plugin, () ->
                    plugin.getMuteEnforcementService().showChatMuteScreen(player));
            return;
        }

        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        Optional<String> filtered = chatFilterService.processOutgoingMessage(player, plain);
        if (filtered.isEmpty()) {
            event.setCancelled(true);
            return;
        }
        if (!filtered.get().equals(plain)) {
            event.message(TextUtil.parse(filtered.get()));
        }
    }
}
