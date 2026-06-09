package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatHistoryHolder;
import net.rarsmp.rarutils.chatfilter.ChatViolation;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatHistoryListener implements Listener {

    private final RarUtils plugin;
    private final Set<UUID> navigating = ConcurrentHashMap.newKeySet();

    public ChatHistoryListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChatHistoryHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        FileConfiguration config = plugin.getChatFilterConfig();
        int slot = event.getSlot();

        if (holder.view() == ChatHistoryHolder.View.DETAIL) {
            int closeSlot = config.getInt("gui.detail.close-slot", 22);
            if (slot == closeSlot) {
                SoundUtil.play(player, config, "ui-click");
                navigating.add(player.getUniqueId());
                reopenList(player, holder);
            }
            return;
        }

        int previousSlot = controlSlot(config, "gui.history.controls.previous-page", 45);
        int filterSlot = controlSlot(config, "gui.history.controls.filter", 47);
        int searchSlot = controlSlot(config, "gui.history.controls.search", 48);
        int refreshSlot = controlSlot(config, "gui.history.controls.refresh", 49);
        int sortSlot = controlSlot(config, "gui.history.controls.sort", 50);
        int nextSlot = controlSlot(config, "gui.history.controls.next-page", 53);
        int pageSize = config.getInt("gui.history.content-slots", 45);

        if (slot >= 0 && slot < pageSize) {
            var entries = plugin.getChatFilterService().queryForPlayer(
                    holder.targetUuid(), holder.sort(), holder.filter(), holder.searchQuery());
            var pageEntries = plugin.getChatFilterService().page(entries, holder.page(), pageSize);
            if (slot < pageEntries.size()) {
                SoundUtil.play(player, config, "ui-click");
                plugin.getChatHistoryGuiService().openDetail(player, pageEntries.get(slot), holder);
            }
            return;
        }

        if (slot != previousSlot && slot != filterSlot && slot != searchSlot
                && slot != refreshSlot && slot != sortSlot && slot != nextSlot) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            reopen(player, holder, holder.page() - 1, holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "page-turn");
            reopen(player, holder, holder.page() + 1, holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == refreshSlot) {
            plugin.getChatFilterService().loadStorage();
            reopen(player, holder, holder.page(), holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == sortSlot) {
            reopen(player, holder, 0, holder.sort().toggle(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == filterSlot) {
            reopen(player, holder, 0, holder.sort(), holder.filter().next(), holder.searchQuery());
            return;
        }
        if (slot == searchSlot) {
            player.closeInventory();
            plugin.getSignSearchService().openChatHistorySearch(player, holder);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChatHistoryHolder holder)) {
            return;
        }
        if (holder.view() != ChatHistoryHolder.View.DETAIL) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (plugin.getSignSearchService().getPending(player.getUniqueId()) != null) {
            return;
        }
        if (navigating.remove(player.getUniqueId())) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> reopenList(player, holder));
    }

    private void reopenList(Player player, ChatHistoryHolder holder) {
        plugin.getChatHistoryGuiService().open(
                player,
                holder.targetUuid(),
                holder.targetName(),
                holder.page(),
                holder.sort(),
                holder.filter(),
                holder.searchQuery()
        );
    }

    private void reopen(Player player, ChatHistoryHolder holder, int page, ChatViolationSort sort,
                        ChatViolationFilter filter, String searchQuery) {
        plugin.getChatHistoryGuiService().open(
                player, holder.targetUuid(), holder.targetName(), page, sort, filter, searchQuery);
    }

    private boolean hasNextPage(ChatHistoryHolder holder) {
        int pageSize = plugin.getChatFilterConfig().getInt("gui.history.content-slots", 45);
        var entries = plugin.getChatFilterService().queryForPlayer(
                holder.targetUuid(), holder.sort(), holder.filter(), holder.searchQuery());
        int totalPages = plugin.getChatFilterService().pageCount(entries.size(), pageSize);
        return holder.page() + 1 < totalPages;
    }

    private int controlSlot(FileConfiguration config, String path, int fallback) {
        ConfigurationSection section = config.getConfigurationSection(path);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
