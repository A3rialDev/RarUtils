package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;

public final class WorthListener implements Listener {

    private final RarUtils plugin;

    public WorthListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        ItemWorthService worth = plugin.getItemWorthService();
        if (worth == null || !worth.isEnabled()) {
            return;
        }
        ItemStack item = event.getItem().getItemStack();
        if (item.getType() == org.bukkit.Material.SPAWNER && plugin.getSpawnerService() != null) {
            net.rarsmp.rarutils.spawner.SpawnerItems.refresh(plugin, item);
            return;
        }
        plugin.getItemWorthService().applyWorth(item);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockDrop(BlockDropItemEvent event) {
        if (!worthEnabled()) {
            return;
        }
        event.getItems().forEach(entity -> plugin.getItemWorthService().applyWorth(entity.getItemStack()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!worthEnabled()) {
            return;
        }
        ItemStack result = event.getCurrentItem();
        if (result != null) {
            plugin.getItemWorthService().applyWorth(result);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (!worthEnabled()) {
            return;
        }
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || event.getCaught() == null) {
            return;
        }
        if (event.getCaught() instanceof org.bukkit.entity.Item itemEntity) {
            plugin.getItemWorthService().applyWorth(itemEntity.getItemStack());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClickApplyWorth(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof WorthHolder) {
            return;
        }
        if (plugin.getCrateSystem() != null && plugin.getCrateSystem().isCrateInventory(event.getInventory().getHolder())) {
            return;
        }
        runApplyWorth(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryDragApplyWorth(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof WorthHolder) {
            return;
        }
        if (plugin.getCrateSystem() != null && plugin.getCrateSystem().isCrateInventory(event.getInventory().getHolder())) {
            return;
        }
        runApplyWorth(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        runApplyWorth(event.getPlayer());
    }

    private boolean worthEnabled() {
        ItemWorthService worth = plugin.getItemWorthService();
        return worth != null && worth.isEnabled();
    }

    private void runApplyWorth(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            ItemWorthService worth = plugin.getItemWorthService();
            if (worth == null) {
                return;
            }
            if (!worth.isEnabled()) {
                stripWorthFromPlayer(player, worth);
                return;
            }
            worth.applyWorthToPlayer(player);
        });
    }

    private void stripWorthFromPlayer(Player player, ItemWorthService worth) {
        for (ItemStack item : player.getInventory().getStorageContents()) {
            worth.stripWorth(item);
        }
        for (ItemStack item : player.getInventory().getArmorContents()) {
            worth.stripWorth(item);
        }
        worth.stripWorth(player.getInventory().getItemInOffHand());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof WorthHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        FileConfiguration config = plugin.getEconomyConfig();
        int slot = event.getSlot();
        int previousSlot = controlSlot(config, "previous-page", 45);
        int searchSlot = controlSlot(config, "search", 48);
        int refreshSlot = controlSlot(config, "refresh", 49);
        int sortSlot = controlSlot(config, "sort", 50);
        int nextSlot = controlSlot(config, "next-page", 53);

        if (slot != previousSlot && slot != searchSlot && slot != refreshSlot && slot != sortSlot && slot != nextSlot) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        SoundUtil.play(player, config, "worth-ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "worth-page-turn");
            reopen(player, holder.page() - 1, holder.sort(), holder.searchQuery());
            return;
        }
        if (slot == nextSlot && hasNextPage(holder)) {
            SoundUtil.play(player, config, "worth-page-turn");
            reopen(player, holder.page() + 1, holder.sort(), holder.searchQuery());
            return;
        }
        if (slot == refreshSlot) {
            plugin.getSellPriceService().reload();
            reopen(player, holder.page(), holder.sort(), holder.searchQuery());
            return;
        }
        if (slot == sortSlot) {
            reopen(player, 0, holder.sort().next(), holder.searchQuery());
            return;
        }
        if (slot == searchSlot) {
            player.closeInventory();
            plugin.getSignSearchService().openWorthSearch(player, holder);
        }
    }

    private boolean hasNextPage(WorthHolder holder) {
        FileConfiguration config = plugin.getEconomyConfig();
        int pageSize = config.getInt("worth.gui.content-slots", 45);
        var entries = plugin.getSellPriceService().query(holder.searchQuery(), holder.sort());
        int totalPages = plugin.getSellPriceService().pageCount(entries.size(), pageSize);
        return holder.page() + 1 < totalPages;
    }

    private void reopen(Player player, int page, WorthSort sort, String searchQuery) {
        plugin.getWorthGuiService().open(player, page, sort, searchQuery);
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("worth.gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
