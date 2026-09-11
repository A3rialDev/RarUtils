package net.rarsmp.rarutils.spawner;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class SpawnerGuiListener implements Listener {

    private final RarUtils plugin;

    public SpawnerGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof SpawnerHolder holder)) {
            return;
        }

        SpawnerData spawner = plugin.getSpawnerGuiService().resolve(holder.getLocationKey());
        if (spawner == null) {
            event.setCancelled(true);
            player.closeInventory();
            return;
        }

        if (holder.getType() == SpawnerHolder.GuiType.STORAGE) {
            handleStorageClick(event, player, holder, spawner);
            return;
        }

        event.setCancelled(true);
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }
        SoundUtil.play(player, plugin.getSpawnersConfig(), "gui-click");

        switch (holder.getType()) {
            case MAIN -> handleMain(player, holder, spawner, event.getRawSlot());
            case CONFIRM_SELL -> handleConfirmSell(player, holder, spawner, event.getRawSlot());
            default -> {
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof SpawnerHolder holder)) {
            return;
        }
        if (holder.getType() != SpawnerHolder.GuiType.STORAGE) {
            event.setCancelled(true);
            return;
        }

        int topSize = event.getView().getTopInventory().getSize();
        int contentSlots = holder.getContentSlots();
        for (int slot : event.getRawSlots()) {
            if (slot < topSize && slot >= contentSlots) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof SpawnerHolder holder)) {
            return;
        }
        if (holder.getType() != SpawnerHolder.GuiType.STORAGE) {
            return;
        }

        SpawnerData spawner = plugin.getSpawnerGuiService().resolve(holder.getLocationKey());
        if (spawner == null) {
            return;
        }
        syncStoragePage(event.getInventory(), spawner, holder.getPage());
    }

    private void handleStorageClick(InventoryClickEvent event, Player player, SpawnerHolder holder, SpawnerData spawner) {
        var gui = plugin.getSpawnerGuiService();
        int slot = event.getRawSlot();
        Inventory top = event.getView().getTopInventory();
        int topSize = top.getSize();
        int contentSlots = holder.getContentSlots();

        if (slot == gui.storageCloseSlot() && event.getClickedInventory() == top) {
            event.setCancelled(true);
            SoundUtil.play(player, plugin.getSpawnersConfig(), "gui-click");
            syncStoragePage(top, spawner, holder.getPage());
            gui.openMain(player, spawner);
            return;
        }
        if (slot == gui.storagePrevSlot() && event.getClickedInventory() == top) {
            event.setCancelled(true);
            SoundUtil.play(player, plugin.getSpawnersConfig(), "gui-click");
            syncStoragePage(top, spawner, holder.getPage());
            if (holder.getPage() > 0) {
                gui.openStorage(player, spawner, holder.getPage() - 1);
            }
            return;
        }
        if (slot == gui.storageNextSlot() && event.getClickedInventory() == top) {
            event.setCancelled(true);
            SoundUtil.play(player, plugin.getSpawnersConfig(), "gui-click");
            syncStoragePage(top, spawner, holder.getPage());
            int perPage = plugin.getSpawnerService().storageSlotsPerPage();
            int pages = Math.max(1, (int) Math.ceil(spawner.getStorage().size() / (double) perPage));
            if (holder.getPage() + 1 < pages) {
                gui.openStorage(player, spawner, holder.getPage() + 1);
            }
            return;
        }
        if (slot == gui.storageSellSlot() && event.getClickedInventory() == top) {
            event.setCancelled(true);
            SoundUtil.play(player, plugin.getSpawnersConfig(), "gui-click");
            syncStoragePage(top, spawner, holder.getPage());
            if (plugin.getEconomyService() == null) {
                MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "economy-disabled");
                SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
                return;
            }
            if (plugin.getSpawnerService().calculateSellValue(spawner) <= 0.0) {
                MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "nothing-to-sell");
                SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
                return;
            }
            gui.openSellConfirmation(player, spawner, holder.getPage());
            return;
        }
        if (slot == gui.storageDropAllSlot() && event.getClickedInventory() == top) {
            event.setCancelled(true);
            SoundUtil.play(player, plugin.getSpawnersConfig(), "gui-click");
            syncStoragePage(top, spawner, holder.getPage());
            if (plugin.getSpawnerService().countStorageItems(spawner) <= 0) {
                return;
            }
            dropStorage(player, spawner);
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "dropped");
            SoundUtil.play(player, plugin.getSpawnersConfig(), "success");
            gui.openStorage(player, spawner, holder.getPage());
            return;
        }

        if ((slot >= 0 && slot < contentSlots && event.getClickedInventory() == top) || slot >= topSize) {
            Bukkit.getScheduler().runTask(plugin, () -> syncStoragePage(top, spawner, holder.getPage()));
            return;
        }

        event.setCancelled(true);
    }

    private void syncStoragePage(Inventory inventory, SpawnerData spawner, int page) {
        plugin.getSpawnerService().syncStoragePage(spawner, inventory, page);
    }

    private void handleMain(Player player, SpawnerHolder holder, SpawnerData spawner, int slot) {
        var gui = plugin.getSpawnerGuiService();
        if (slot == gui.mainStorageSlot()) {
            gui.openStorage(player, spawner, 0);
            return;
        }
        if (slot == gui.mainXpSlot()) {
            if (spawner.getStoredXp() <= 0) {
                MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "no-xp-to-claim");
                SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
                return;
            }
            int xp = spawner.claimStoredXp();
            player.giveExp(xp);
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "xp-claimed", "{xp}", String.valueOf(xp));
            SoundUtil.play(player, plugin.getSpawnersConfig(), "xp-claim");
            gui.openMain(player, spawner);
        }
    }

    private void handleConfirmSell(Player player, SpawnerHolder holder, SpawnerData spawner, int slot) {
        var gui = plugin.getSpawnerGuiService();
        if (slot == gui.cancelSlot()) {
            gui.openStorage(player, spawner, holder.getPage());
            return;
        }
        if (slot != gui.confirmSlot()) {
            return;
        }
        if (plugin.getEconomyService() == null) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "economy-disabled");
            return;
        }
        double total = plugin.getSpawnerService().calculateSellValue(spawner);
        if (total <= 0.0) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "nothing-to-sell");
            SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
            gui.openStorage(player, spawner, holder.getPage());
            return;
        }
        plugin.getSpawnerService().clearStorage(spawner);
        plugin.getEconomyService().addBalance(player, total);
        plugin.getEconomyService().logSell(player, total, plugin.getEconomyService().getBalance(player));
        MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "sold",
                "{amount}", plugin.getEconomyService().format(total));
        SoundUtil.play(player, plugin.getSpawnersConfig(), "success");
        gui.openStorage(player, spawner, holder.getPage());
    }

    private void dropStorage(Player player, SpawnerData spawner) {
        Location dropLoc = player.getLocation();
        for (ItemStack item : plugin.getSpawnerService().dropAllStorage(spawner)) {
            if (item != null && !item.getType().isAir()) {
                player.getWorld().dropItemNaturally(dropLoc, item);
            }
        }
    }
}
