package net.rarsmp.rarutils.listener;

import io.papermc.paper.event.player.PlayerOpenSignEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.economy.WorthSort;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.tags.TagsHolder;
import net.rarsmp.rarutils.punish.BanHistoryHolder;
import net.rarsmp.rarutils.punish.BanListHolder;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.SignSearchService;
import net.rarsmp.rarutils.util.SignInputVisibility;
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
        SignSearchService signSearch = plugin.getSignSearchService();
        SignSearchService.PendingSignSearch session = signSearch.getPending(event.getPlayer().getUniqueId());
        if (session != null) {
            signSearch.markEditorOpened(event.getPlayer().getUniqueId());
            SignInputVisibility.hidePhysicalSign(session.signLocation());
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
            case LEADERBOARD -> {
                if (session.leaderboardType() != null) {
                    plugin.getLeaderboardGuiService().markNavigating(player);
                    plugin.getLeaderboardGuiService().openCategory(
                            player, session.leaderboardType(), 0, search);
                }
            }
            case BOUNTIES -> {
                if (plugin.getBountyGuiService() != null) {
                    plugin.getBountyGuiService().markNavigating(player);
                    plugin.getBountyGuiService().open(player, 0, search);
                }
            }
            case TAGS -> {
                if (plugin.getTagsGuiService() != null) {
                    plugin.getTagsGuiService().markNavigating(player);
                    TagsHolder.View view = session.tagsView() != null ? session.tagsView() : TagsHolder.View.BROWSE;
                    plugin.getTagsGuiService().open(player, view, 0, search);
                }
            }
            case WARP_CREATE -> handleWarpCreate(player, search);
            case PUNISH_HISTORY -> {
                BanHistoryHolder state = plugin.getSignSearchService().consumePunishHistorySession(player.getUniqueId());
                if (state != null) {
                    state.search = search.isBlank() ? null : search;
                    state.page = 0;
                    plugin.getMonitorReturnService().markNavigating(player);
                    net.rarsmp.rarutils.punish.BanHistoryGUI.open(player, plugin, state);
                }
            }
            case BAN_LIST -> {
                BanListHolder state = plugin.getSignSearchService().consumeBanListSession(player.getUniqueId());
                if (state != null) {
                    state.search = search.isBlank() ? null : search;
                    state.page = 0;
                    net.rarsmp.rarutils.punish.BanListGUI.open(player, plugin, state);
                }
            }
        }
    }

    private void handleWarpCreate(Player player, String rawName) {
        if (!player.hasPermission("rarutils.warp.set")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "no-permission-set");
            return;
        }
        String name = rawName == null ? "" : rawName.trim().toLowerCase(java.util.Locale.ROOT);
        if (name.isEmpty()) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "usage-setwarp");
            return;
        }
        if (!name.matches("^[a-zA-Z0-9_-]{1,32}$")) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "invalid-name");
            return;
        }
        if (net.rarsmp.rarutils.warp.WarpShortcutListener.commandLabelTaken(name)) {
            MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "reserved-name", "{warp}", name);
            return;
        }
        net.rarsmp.rarutils.warp.Warp warp = net.rarsmp.rarutils.warp.Warp.fromLocation(
                name, plugin.getWarpService().serverName(), player.getLocation());
        plugin.getWarpService().createWarp(warp).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    MessageUtil.sendFeature(player, plugin.getWarpsConfig(), "warp-created", "{warp}", name);
                    if (plugin.getWarpGuiService() != null) {
                        plugin.getWarpGuiService().open(player);
                    }
                }));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getSignSearchService().cleanup(event.getPlayer());
    }
}
