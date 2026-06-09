package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpHolder;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

public final class RtpGuiListener implements Listener {

    private final RarUtils plugin;

    public RtpGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RtpHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        event.setCancelled(true);

        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir()) {
            return;
        }

        RtpTargetWorld type = plugin.getRtpGuiService().typeForSlot(event.getSlot());
        if (type == null) {
            return;
        }

        FileConfiguration config = plugin.getRtpConfig();
        if (!plugin.getRtpWorldToggleService().isEnabled(type)) {
            int slot = event.getSlot();
            ItemStack original = item.clone();
            event.getView().getTopInventory().setItem(slot, new ItemStack(Material.BARRIER));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    event.getView().getTopInventory().setItem(slot, original);
                }
            }, 6L);
            MessageUtil.sendFeature(player, config, "world-closed", "{world}", type.prettyName());
            SoundUtil.play(player, config, "teleport-cancel");
            player.closeInventory();
            return;
        }

        if (plugin.getRtpCooldownService().isOnCooldown(player)) {
            int remaining = plugin.getRtpCooldownService().getRemainingSeconds(player);
            MessageUtil.sendFeature(player, config, "cooldown", "{seconds}", String.valueOf(remaining));
            player.closeInventory();
            return;
        }

        plugin.getRtpTeleportService().enqueueTeleport(player, type);
        player.closeInventory();
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof RtpHolder && event.getPlayer() instanceof Player player) {
            plugin.getRtpGuiService().stopTracking(player);
        }
    }
}
