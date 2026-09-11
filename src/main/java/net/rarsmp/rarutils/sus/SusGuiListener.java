package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public final class SusGuiListener implements Listener {

    private final RarUtils plugin;

    public SusGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!(holder instanceof SusHolder susHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player viewer)) {
            return;
        }
        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }
        int slot = event.getRawSlot();
        var config = plugin.getSusConfig();
        if (slot == config.getInt("gui.refresh-slot", 49)) {
            plugin.getSusGuiService().open(viewer, susHolder.page());
            return;
        }
        if (slot == config.getInt("gui.prev-slot", 48)) {
            plugin.getSusGuiService().open(viewer, Math.max(0, susHolder.page() - 1));
            return;
        }
        if (slot == config.getInt("gui.next-slot", 50)) {
            plugin.getSusGuiService().open(viewer, susHolder.page() + 1);
            return;
        }
        UUID targetId = susHolder.entryAtSlot(slot);
        if (targetId == null) {
            return;
        }

        SuspicionService suspicion = plugin.getSuspicionService();
        if (suspicion.isBanned(targetId)) {
            MessageUtil.sendFeature(viewer, config, "target-banned");
            return;
        }

        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            MessageUtil.sendFeature(viewer, config, "target-offline");
            return;
        }

        viewer.teleport(target.getLocation());
        MessageUtil.sendFeature(viewer, config, "teleported", "{player}", target.getName());
    }
}
