package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatHistoryHolder;
import net.rarsmp.rarutils.chatfilter.ChatMonitorHolder;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.economy.WorthHolder;
import net.rarsmp.rarutils.economy.WorthSort;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistoryHolder;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SignSearchService {

    private static final long SUBMIT_DELAY_MS = 400L;

    public enum SearchContext {
        STAFF_HISTORY,
        CHAT_HISTORY,
        CHAT_MONITOR,
        WORTH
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
            Location signLocation
    ) {
    }

    private final RarUtils plugin;
    private final Map<UUID, PendingSignSearch> pending = new ConcurrentHashMap<>();
    private final Map<UUID, Long> editorOpenedAt = new ConcurrentHashMap<>();

    public SignSearchService(RarUtils plugin) {
        this.plugin = plugin;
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
                null
        ));
    }

    private void openSearch(Player player, String currentQuery, PendingSignSearch sessionTemplate) {
        cleanup(player);

        Location signLocation = findSignLocation(player);
        Block block = signLocation.getBlock();
        block.setType(Material.OAK_SIGN, false);

        Sign sign = (Sign) block.getState();
        SignSide side = sign.getSide(Side.FRONT);
        side.line(0, Component.empty());
        side.line(1, Component.text("Type here", NamedTextColor.GRAY));
        side.line(2, Component.empty());
        side.line(3, Component.empty());

        if (currentQuery != null && !currentQuery.isBlank()) {
            side.line(0, Component.text(currentQuery, NamedTextColor.WHITE));
        }

        sign.update(true, false);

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
                signLocation.clone()
        );

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                restoreBlock(signLocation);
                return;
            }
            pending.put(player.getUniqueId(), session);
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
        if (text == null || text.isBlank()) {
            return false;
        }
        return !text.equalsIgnoreCase("Search")
                && !text.equalsIgnoreCase("Type command")
                && !text.equalsIgnoreCase("Type here");
    }
}
