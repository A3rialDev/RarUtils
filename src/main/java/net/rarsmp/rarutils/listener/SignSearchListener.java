package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.PlayerOpenSignEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.economy.WorthSort;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.SignSearchService;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class SignSearchListener implements Listener {

    private final RarUtils plugin;

    public SignSearchListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerOpenSign(PlayerOpenSignEvent event) {
        if (plugin.getSignSearchService().getPending(event.getPlayer().getUniqueId()) != null) {
            plugin.getSignSearchService().markEditorOpened(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        Player player = event.getPlayer();
        SignSearchService signSearch = plugin.getSignSearchService();
        SignSearchService.PendingSignSearch session = signSearch.getPending(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (!event.getBlock().getLocation().equals(session.signLocation())) {
            return;
        }
        if (!signSearch.canSubmit(player.getUniqueId())) {
            return;
        }

        StringBuilder query = new StringBuilder();
        for (int i = 0; i < event.lines().size(); i++) {
            String text = PlainTextComponentSerializer.plainText().serialize(event.lines().get(i)).trim();
            if (!signSearch.isSearchLine(text)) {
                continue;
            }
            if (!query.isEmpty()) {
                query.append(' ');
            }
            query.append(text);
        }

        Location signLocation = session.signLocation().clone();
        signSearch.consume(player);
        signSearch.restoreBlock(signLocation);

        String search = query.toString();
        plugin.getServer().getScheduler().runTask(plugin, () -> openResult(player, session, search));
    }

    private void openResult(Player player, SignSearchService.PendingSignSearch session, String search) {
        switch (session.context()) {
            case STAFF_HISTORY -> plugin.getStaffHistoryGuiService().open(
                    player,
                    session.targetUuid(),
                    session.targetName(),
                    0,
                    session.staffSort(),
                    session.staffFilter(),
                    search
            );
            case CHAT_HISTORY -> plugin.getChatHistoryGuiService().open(
                    player,
                    session.targetUuid(),
                    session.targetName(),
                    0,
                    session.chatSort(),
                    session.chatFilter(),
                    search
            );
            case CHAT_MONITOR -> plugin.getChatMonitorGuiService().open(
                    player,
                    0,
                    session.chatSort(),
                    session.chatFilter(),
                    search
            );
            case WORTH -> plugin.getWorthGuiService().open(
                    player,
                    0,
                    session.worthSort() != null ? session.worthSort() : WorthSort.NAME_A_TO_Z,
                    search
            );
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getSignSearchService().cleanup(event.getPlayer());
    }
}
