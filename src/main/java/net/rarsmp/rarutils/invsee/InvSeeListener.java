package net.rarsmp.rarutils.invsee;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.List;

public final class InvSeeListener implements Listener {

    private final RarUtils plugin;

    public InvSeeListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getFeatureManager().isEnabled("invsee")) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.getInventorySnapshotService().snapshot(player, InventorySnapshotReason.JOIN);
            }
        }, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (!plugin.getFeatureManager().isEnabled("invsee")) {
            return;
        }
        Player player = event.getPlayer();
        plugin.getInventorySnapshotService().snapshot(player, InventorySnapshotReason.QUIT);
        plugin.getInventorySnapshotService().clearFingerprint(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getFeatureManager().isEnabled("invsee")) {
            return;
        }
        plugin.getInventorySnapshotService().snapshot(event.getEntity(), InventorySnapshotReason.DEATH);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!plugin.getFeatureManager().isEnabled("invsee")) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof InvSeeHolder holder) {
            Player target = Bukkit.getPlayer(holder.targetUuid());
            if (target != null && target.isOnline()) {
                PlayerInventoryLayout.copyFromGui(event.getInventory(), target);
                plugin.getInventorySnapshotService().snapshot(target, InventorySnapshotReason.INVSEE);
            }
            return;
        }
        if (event.getInventory().getHolder() instanceof InvRollbackHolder) {
            return;
        }
        plugin.getInventorySnapshotService().snapshotIfChanged(player, InventorySnapshotReason.CHANGE);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof InvSeeHolder) {
            handleInvSeeClick(event);
            return;
        }
        if (event.getInventory().getHolder() instanceof InvRollbackHolder holder) {
            handleRollbackClick(event, player, holder);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof InvSeeHolder)) {
            return;
        }
        for (int slot : event.getRawSlots()) {
            if (slot < PlayerInventoryLayout.GUI_SIZE && !PlayerInventoryLayout.isMappedGuiSlot(slot)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClickSync(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof InvSeeHolder holder)) {
            return;
        }
        scheduleInvSeeSync(event.getInventory(), holder);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryDragSync(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof InvSeeHolder holder)) {
            return;
        }
        scheduleInvSeeSync(event.getInventory(), holder);
    }

    private void scheduleInvSeeSync(org.bukkit.inventory.Inventory gui, InvSeeHolder holder) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player target = Bukkit.getPlayer(holder.targetUuid());
            if (target != null && target.isOnline()) {
                PlayerInventoryLayout.copyFromGui(gui, target);
            }
        });
    }

    private void handleInvSeeClick(InventoryClickEvent event) {
        int rawSlot = event.getRawSlot();
        if (rawSlot >= 0 && rawSlot < PlayerInventoryLayout.GUI_SIZE && !PlayerInventoryLayout.isMappedGuiSlot(rawSlot)) {
            event.setCancelled(true);
            return;
        }
        if (event.isShiftClick() && event.getClickedInventory() != event.getView().getTopInventory()) {
            event.setCancelled(true);
            return;
        }
        if (event.getClickedInventory() == event.getView().getBottomInventory()
                && event.getWhoClicked() instanceof Player viewer
                && viewer.getUniqueId().equals(((InvSeeHolder) event.getInventory().getHolder()).targetUuid())) {
            event.setCancelled(true);
        }
    }

    private void handleRollbackClick(InventoryClickEvent event, Player staff, InvRollbackHolder holder) {
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getInvSeeConfig();
        int slot = event.getSlot();
        int pageSize = config.getInt("rollback.gui.content-slots", 45);

        int previousSlot = controlSlot(config, "previous-page", 45);
        int refreshSlot = controlSlot(config, "refresh", 49);
        int nextSlot = controlSlot(config, "next-page", 53);

        SoundUtil.play(staff, config, "ui-click");

        if (slot == previousSlot && holder.page() > 0) {
            SoundUtil.play(staff, config, "page-turn");
            plugin.getInvRollbackGuiService().open(staff, holder.targetUuid(), holder.targetName(), holder.page() - 1);
            return;
        }
        if (slot == nextSlot) {
            List<InventorySnapshot> all = plugin.getInventorySnapshotService().query(holder.targetUuid());
            int totalPages = plugin.getInventorySnapshotService().pageCount(all.size(), pageSize);
            if (holder.page() + 1 < totalPages) {
                SoundUtil.play(staff, config, "page-turn");
                plugin.getInvRollbackGuiService().open(staff, holder.targetUuid(), holder.targetName(), holder.page() + 1);
            }
            return;
        }
        if (slot == refreshSlot) {
            plugin.getInventorySnapshotService().load();
            plugin.getInvRollbackGuiService().open(staff, holder.targetUuid(), holder.targetName(), holder.page());
            return;
        }
        if (slot < 0 || slot >= pageSize) {
            return;
        }

        List<InventorySnapshot> page = plugin.getInventorySnapshotService().page(
                plugin.getInventorySnapshotService().query(holder.targetUuid()),
                holder.page(),
                pageSize);
        if (slot >= page.size()) {
            return;
        }

        Player target = Bukkit.getPlayer(holder.targetUuid());
        if (target == null || !target.isOnline()) {
            MessageUtil.sendFeature(staff, config, "target-offline");
            SoundUtil.play(staff, config, "fail");
            return;
        }

        InventorySnapshot snapshot = page.get(slot);
        if (!plugin.getInventorySnapshotService().restore(target, snapshot.id())) {
            MessageUtil.sendFeature(staff, config, "rollback-failed");
            SoundUtil.play(staff, config, "fail");
            return;
        }

        MessageUtil.sendFeature(staff, config, "rollback-success",
                "{player}", target.getName(),
                "{id}", String.valueOf(snapshot.id()));
        SoundUtil.play(staff, config, "success");
        plugin.getInvRollbackGuiService().open(staff, holder.targetUuid(), holder.targetName(), holder.page());
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        ConfigurationSection section = config.getConfigurationSection("rollback.gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }
}
