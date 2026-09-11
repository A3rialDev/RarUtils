package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatHistoryHolder;
import net.rarsmp.rarutils.chatfilter.ChatMonitorHolder;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.chatfilter.ChatViolationView;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class ChatMonitorListener implements Listener {

    private final RarUtils plugin;

    public ChatMonitorListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChatMonitorHolder holder)) {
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
        int previousSlot = controlSlot(config, "gui.monitor.controls.previous-page", 45);
        int searchSlot = controlSlot(config, "gui.monitor.controls.search", 48);
        int refreshSlot = controlSlot(config, "gui.monitor.controls.refresh", 49);
        int sortSlot = controlSlot(config, "gui.monitor.controls.sort", 50);
        int nextSlot = controlSlot(config, "gui.monitor.controls.next-page", 53);
        int pageSize = config.getInt("gui.monitor.content-slots", 45);

        if (slot >= 0 && slot < pageSize) {
            var entries = plugin.getChatFilterService().queryMonitor(holder.sort(), holder.filter(), holder.searchQuery());
            var pageEntries = plugin.getChatFilterService().page(entries, holder.page(), pageSize);
            if (slot < pageEntries.size()) {
                SoundUtil.play(player, config, "ui-click");
                var violation = pageEntries.get(slot);
                ChatHistoryHolder parent = new ChatHistoryHolder(
                        violation.playerUuid(),
                        violation.playerName(),
                        holder.page(),
                        holder.sort(),
                        holder.filter(),
                        holder.searchQuery(),
                        ChatHistoryHolder.ListSource.GLOBAL_MONITOR
                );
                plugin.getChatHistoryGuiService().openDetail(player, violation, parent);
            }
            return;
        }

        if (slot != previousSlot && slot != searchSlot
                && slot != refreshSlot && slot != sortSlot && slot != nextSlot) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        SoundUtil.play(player, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            reopen(player, holder.page() - 1, holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "page-turn");
            reopen(player, holder.page() + 1, holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == refreshSlot) {
            plugin.getChatFilterService().loadStorage();
            reopen(player, holder.page(), holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == sortSlot) {
            ChatViolationView nextView = new ChatViolationView(holder.filter(), holder.sort()).next();
            reopen(player, 0, nextView.sort(), nextView.filter(), holder.searchQuery());
            return;
        }
        if (slot == searchSlot) {
            player.closeInventory();
            plugin.getSignSearchService().openChatMonitorSearch(player, holder);
        }
    }

    private void reopen(Player player, int page, ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        plugin.getChatMonitorGuiService().open(player, page, sort, filter, searchQuery);
    }

    private boolean hasNextPage(ChatMonitorHolder holder) {
        int pageSize = plugin.getChatFilterConfig().getInt("gui.monitor.content-slots", 45);
        var entries = plugin.getChatFilterService().queryMonitor(holder.sort(), holder.filter(), holder.searchQuery());
        int totalPages = plugin.getChatFilterService().pageCount(entries.size(), pageSize);
        return holder.page() + 1 < totalPages;
    }

    private int controlSlot(FileConfiguration config, String path, int fallback) {
        ConfigurationSection section = config.getConfigurationSection(path);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
