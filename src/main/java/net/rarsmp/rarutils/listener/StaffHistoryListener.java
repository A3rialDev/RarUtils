package net.rarsmp.rarutils.listener;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistoryHolder;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import net.rarsmp.rarutils.staffhistory.StaffHistoryView;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class StaffHistoryListener implements Listener {

    private final RarUtils plugin;

    public StaffHistoryListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (!plugin.getFeatureManager().isEnabled("staffhistory")) {
            return;
        }
        plugin.getStaffHistoryService().logWorldChange(
                event.getPlayer(),
                event.getFrom().getName(),
                event.getPlayer().getWorld().getName()
        );
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getFeatureManager().isEnabled("staffhistory")) {
            return;
        }
        plugin.getStaffHistoryService().logEvent(
                event.getPlayer(),
                "Joined the game",
                "Logged in at " + locationSummary(event.getPlayer()),
                true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getFeatureManager().isEnabled("staffhistory")) {
            return;
        }
        plugin.getStaffHistoryService().logEvent(
                event.getPlayer(),
                "Left the game",
                "Disconnected from " + locationSummary(event.getPlayer()),
                true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getFeatureManager().isEnabled("staffhistory")) {
            return;
        }
        Player player = event.getEntity();
        String detail = "Died";
        if (event.deathMessage() != null) {
            detail = PlainTextComponentSerializer.plainText().serialize(event.deathMessage());
        } else if (player.getKiller() != null) {
            detail = "Killed by " + player.getKiller().getName();
        }
        plugin.getStaffHistoryService().logEvent(
                player,
                "Died",
                detail + " at " + locationSummary(player),
                false);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof StaffHistoryHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        FileConfiguration config = plugin.getStaffHistoryConfig();
        int slot = event.getSlot();
        int previousSlot = controlSlot(config, "previous-page", 45);
        int searchSlot = controlSlot(config, "search", 48);
        int refreshSlot = controlSlot(config, "refresh", 49);
        int sortSlot = controlSlot(config, "sort", 50);
        int nextSlot = controlSlot(config, "next-page", 53);

        if (slot != previousSlot && slot != sortSlot && slot != refreshSlot && slot != searchSlot && slot != nextSlot) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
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
            plugin.getStaffHistoryService().load();
            reopen(player, holder, holder.page(), holder.sort(), holder.filter(), holder.searchQuery());
            return;
        }
        if (slot == sortSlot) {
            StaffHistoryView nextView = new StaffHistoryView(holder.filter(), holder.sort()).next();
            reopen(player, holder, 0, nextView.sort(), nextView.filter(), holder.searchQuery());
            return;
        }
        if (slot == searchSlot) {
            player.closeInventory();
            plugin.getSignSearchService().openStaffHistorySearch(player, holder);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof StaffHistoryHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (plugin.getSignSearchService().getPending(player.getUniqueId()) != null) {
            return;
        }
    }

    private boolean hasNextPage(StaffHistoryHolder holder) {
        FileConfiguration config = plugin.getStaffHistoryConfig();
        int pageSize = config.getInt("gui.content-slots", 45);
        var entries = plugin.getStaffHistoryService().query(
                holder.targetUuid(), holder.filter(), holder.sort(), holder.searchQuery());
        int totalPages = plugin.getStaffHistoryService().pageCount(entries.size(), pageSize);
        return holder.page() + 1 < totalPages;
    }

    private void reopen(Player player, StaffHistoryHolder holder, int page, StaffHistorySort sort,
                        StaffHistoryFilter filter, String searchQuery) {
        if (plugin.getMonitorReturnService() != null) {
            plugin.getMonitorReturnService().markNavigating(player);
        }
        plugin.getStaffHistoryGuiService().open(
                player,
                holder.targetUuid(),
                holder.targetName(),
                page,
                sort,
                filter,
                searchQuery
        );
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }

    private String locationSummary(Player player) {
        Location location = player.getLocation();
        return location.getWorld().getName()
                + " (" + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + ")";
    }
}
