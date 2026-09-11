package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatHistoryHolder;
import net.rarsmp.rarutils.chatfilter.ChatMonitorHolder;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.economy.WorthHolder;
import net.rarsmp.rarutils.economy.WorthSort;
import net.rarsmp.rarutils.bounty.BountyHolder;
import net.rarsmp.rarutils.stats.LeaderboardHolder;
import net.rarsmp.rarutils.stats.LeaderboardType;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistoryHolder;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import net.rarsmp.rarutils.punish.BanHistoryHolder;
import net.rarsmp.rarutils.punish.BanListHolder;
import net.rarsmp.rarutils.tags.TagsHolder;
import net.rarsmp.rarutils.util.SignInputLayout;
import net.rarsmp.rarutils.util.SignInputVisibility;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SignSearchService {

    private static final long SUBMIT_DELAY_MS = 400L;

    public enum SearchContext {
        STAFF_HISTORY,
        CHAT_HISTORY,
        CHAT_MONITOR,
        WORTH,
        LEADERBOARD,
        BOUNTIES,
        TAGS,
        WARP_CREATE,
        PUNISH_HISTORY,
        BAN_LIST
    }

    public record PendingSignSearch(
            SearchContext context,
            UUID targetUuid,
            String targetName,
            int page,
            StaffHistorySort staffSort,
            StaffHistoryFilter staffFilter,
            ChatViolationSort chatSort,
            ChatViolationFilter chatFilter,
            WorthSort worthSort,
            String previousSearch,
            Location signLocation,
            LeaderboardType leaderboardType,
            TagsHolder.View tagsView
    ) {
    }

    private final RarUtils plugin;
    private final Map<UUID, PendingSignSearch> pending = new ConcurrentHashMap<>();
    private final Map<UUID, Long> editorOpenedAt = new ConcurrentHashMap<>();
    private final Map<UUID, BanHistoryHolder> punishHistorySessions = new ConcurrentHashMap<>();
    private final Map<UUID, BanListHolder> banListSessions = new ConcurrentHashMap<>();

    public SignSearchService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openWarpCreate(Player player) {
        openSearch(player, "", new PendingSignSearch(
                SearchContext.WARP_CREATE,
                null,
                "",
                0,
                null,
                null,
                null,
                null,
                null,
                "",
                null,
                null,
                null
        ));
    }

    public void openTagsSearch(Player player, TagsHolder holder) {
        openSearch(player, holder.search(), new PendingSignSearch(
                SearchContext.TAGS,
                null,
                "",
                holder.page(),
                null,
                null,
                null,
                null,
                null,
                holder.search(),
                null,
                null,
                holder.view()
        ));
    }

    public void openStaffHistorySearch(Player player, StaffHistoryHolder holder) {
        openSearch(player, holder.searchQuery(), new PendingSignSearch(
                SearchContext.STAFF_HISTORY,
                holder.targetUuid(),
                holder.targetName(),
                holder.page(),
                holder.sort(),
                holder.filter(),
                null,
                null,
                null,
                holder.searchQuery(),
                null,
                null,
                null
        ));
    }

    public void openLeaderboardSearch(Player player, LeaderboardHolder holder) {
        openSearch(player, holder.searchQuery(), new PendingSignSearch(
                SearchContext.LEADERBOARD,
                null,
                "",
                holder.page(),
                null,
                null,
                null,
                null,
                null,
                holder.searchQuery(),
                null,
                holder.type(),
                null
        ));
    }

    public void openBountySearch(Player player, BountyHolder holder) {
        openSearch(player, holder.searchQuery(), new PendingSignSearch(
                SearchContext.BOUNTIES,
                null,
                "",
                holder.page(),
                null,
                null,
                null,
                null,
                null,
                holder.searchQuery(),
                null,
                null,
                null
        ));
    }

    public void openChatHistorySearch(Player player, ChatHistoryHolder holder) {
        openSearch(player, holder.searchQuery(), new PendingSignSearch(
                SearchContext.CHAT_HISTORY,
                holder.targetUuid(),
                holder.targetName(),
                holder.page(),
                null,
                null,
                holder.sort(),
                holder.filter(),
                null,
                holder.searchQuery(),
                null,
                null,
                null
        ));
    }

    public void openWorthSearch(Player player, WorthHolder holder) {
        openSearch(player, holder.searchQuery(), new PendingSignSearch(
                SearchContext.WORTH,
                null,
                "",
                holder.page(),
                null,
                null,
                null,
                null,
                holder.sort(),
                holder.searchQuery(),
                null,
                null,
                null
        ));
    }

    public void openChatMonitorSearch(Player player, ChatMonitorHolder holder) {
        openSearch(player, holder.searchQuery(), new PendingSignSearch(
                SearchContext.CHAT_MONITOR,
                null,
                "",
                holder.page(),
                null,
                null,
                holder.sort(),
                holder.filter(),
                null,
                holder.searchQuery(),
                null,
                null,
                null
        ));
    }

    public void openPunishHistorySearch(Player player, BanHistoryHolder holder) {
        punishHistorySessions.put(player.getUniqueId(), holder);
        openSearch(player, holder.search == null ? "" : holder.search, new PendingSignSearch(
                SearchContext.PUNISH_HISTORY,
                holder.playerUuid,
                holder.playerName,
                holder.page,
                null,
                null,
                null,
                null,
                null,
                holder.search == null ? "" : holder.search,
                null,
                null,
                null
        ));
    }

    public void openBanListSearch(Player player, BanListHolder holder) {
        banListSessions.put(player.getUniqueId(), holder);
        openSearch(player, holder.search == null ? "" : holder.search, new PendingSignSearch(
                SearchContext.BAN_LIST,
                null,
                "",
                holder.page,
                null,
                null,
                null,
                null,
                null,
                holder.search == null ? "" : holder.search,
                null,
                null,
                null
        ));
    }

    public BanHistoryHolder consumePunishHistorySession(UUID playerId) {
        return punishHistorySessions.remove(playerId);
    }

    public BanListHolder consumeBanListSession(UUID playerId) {
        return banListSessions.remove(playerId);
    }

    private void openSearch(Player player, String currentQuery, PendingSignSearch sessionTemplate) {
        cleanup(player);

        Location signLocation = findSignLocation(player);
        Block block = signLocation.getBlock();
        block.setType(Material.OAK_SIGN, false);

        Sign sign = (Sign) block.getState();
        SignSide side = sign.getSide(Side.FRONT);
        SignInputLayout.apply(side, currentQuery);
        sign.update(true, false);
        SignInputVisibility.hidePhysicalSign(signLocation);

        PendingSignSearch session = new PendingSignSearch(
                sessionTemplate.context(),
                sessionTemplate.targetUuid(),
                sessionTemplate.targetName(),
                sessionTemplate.page(),
                sessionTemplate.staffSort(),
                sessionTemplate.staffFilter(),
                sessionTemplate.chatSort(),
                sessionTemplate.chatFilter(),
                sessionTemplate.worthSort(),
                sessionTemplate.previousSearch(),
                signLocation.clone(),
                sessionTemplate.leaderboardType(),
                sessionTemplate.tagsView()
        );

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                restoreBlock(signLocation);
                return;
            }
            pending.put(player.getUniqueId(), session);
            SignInputVisibility.hidePhysicalSign(signLocation);
            Block freshBlock = signLocation.getBlock();
            if (freshBlock.getState() instanceof Sign freshSign) {
                player.openSign(freshSign, Side.FRONT);
            }
        }, 2L);
    }

    private Location findSignLocation(Player player) {
        Location base = player.getLocation();
        for (int offset = 2; offset <= 5; offset++) {
            Location candidate = new Location(base.getWorld(), base.getBlockX(), base.getBlockY() + offset, base.getBlockZ());
            if (candidate.getBlock().getType().isAir()) {
                return candidate.getBlock().getLocation();
            }
        }
        return new Location(base.getWorld(), base.getBlockX(), base.getBlockY() + 2, base.getBlockZ()).getBlock().getLocation();
    }

    public void markEditorOpened(UUID playerUuid) {
        if (pending.containsKey(playerUuid)) {
            editorOpenedAt.put(playerUuid, System.currentTimeMillis());
        }
    }

    public boolean canSubmit(UUID playerUuid) {
        Long opened = editorOpenedAt.get(playerUuid);
        return opened != null && System.currentTimeMillis() - opened >= SUBMIT_DELAY_MS;
    }

    public PendingSignSearch consume(Player player) {
        editorOpenedAt.remove(player.getUniqueId());
        return pending.remove(player.getUniqueId());
    }

    public PendingSignSearch getPending(UUID playerUuid) {
        return pending.get(playerUuid);
    }

    public void cleanup(Player player) {
        editorOpenedAt.remove(player.getUniqueId());
        punishHistorySessions.remove(player.getUniqueId());
        banListSessions.remove(player.getUniqueId());
        PendingSignSearch session = pending.remove(player.getUniqueId());
        if (session != null) {
            restoreBlock(session.signLocation());
        }
    }

    public void restoreBlock(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        Block block = location.getBlock();
        if (block.getType() == Material.OAK_SIGN || block.getType() == Material.OAK_WALL_SIGN) {
            block.setType(Material.AIR, false);
        }
    }

    public boolean isSearchLine(String text) {
        return !SignInputLayout.isMetaLine(text);
    }
}
