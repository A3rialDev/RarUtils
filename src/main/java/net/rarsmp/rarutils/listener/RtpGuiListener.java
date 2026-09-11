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
        if (!(event.getInventory().getHolder() instanceof RtpHolder holder)) {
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

        if (holder.view() == RtpHolder.View.OVERWORLD_REGIONS) {
            handleRegionClick(player, event.getSlot());
            return;
        }

        if (event.getSlot() == plugin.getRtpGuiService().mainCloseSlot()) {
            closeFully(player);
            return;
        }

        RtpTargetWorld type = plugin.getRtpGuiService().typeForSlot(event.getSlot());
        if (type == null) {
            return;
        }

        if (type == RtpTargetWorld.OVERWORLD && plugin.getRtpGuiService().shouldOpenOverworldCrossServerGui()) {
            plugin.getRtpGuiService().markNavigating(player);
            plugin.getRtpGuiService().openOverworldRegions(player);
            return;
        }

        if (type == RtpTargetWorld.SPAWN) {
            // Only the spawn-point flavour uses the hardcoded spawn teleport; a STATIC
            // spawn item (e.g. "OVERWORLD 0,0") goes through the normal RTP pipeline.
            net.rarsmp.rarutils.rtp.RtpRegionSettings spawnRegion =
                    net.rarsmp.rarutils.rtp.RtpRegionSettings.fromConfig(plugin.getRtpConfig(), RtpTargetWorld.SPAWN);
            if (spawnRegion == null || !spawnRegion.isStaticMode()) {
                if (plugin.getRtpTeleportService() != null) {
                    plugin.getRtpTeleportService().enqueueHardcodedSpawnTeleport(player);
                }
                closeFully(player);
                return;
            }
        }

        beginTeleport(player, type, null);
    }

    private void handleRegionClick(Player player, int slot) {
        if (slot == plugin.getRtpGuiService().closeButtonSlot()) {
            plugin.getRtpGuiService().markNavigating(player);
            plugin.getRtpGuiService().openMain(player);
            return;
        }

        String regionKey = plugin.getRtpGuiService().regionKeyForSlot(slot);
        if (regionKey == null) {
            return;
        }
        beginTeleport(player, RtpTargetWorld.OVERWORLD, regionKey);
    }

    private void beginTeleport(Player player, RtpTargetWorld type, String regionKey) {
        FileConfiguration config = plugin.getRtpConfig();
        if (!plugin.getRtpWorldToggleService().isEnabled(type)) {
            MessageUtil.sendFeature(player, config, "world-closed", "{world}", type.prettyName());
            SoundUtil.play(player, config, "teleport-cancel");
            closeFully(player);
            return;
        }

        if (plugin.getRtpCooldownService().isOnCooldown(player)) {
            int remaining = plugin.getRtpCooldownService().getRemainingSeconds(player);
            MessageUtil.sendFeature(player, config, "cooldown", "{seconds}", String.valueOf(remaining));
            closeFully(player);
            return;
        }

        if (regionKey != null) {
            plugin.getRtpTeleportService().enqueueRegionTeleport(player, regionKey);
        } else {
            plugin.getRtpTeleportService().enqueueTeleport(player, type);
        }
        closeFully(player);
    }

    private void closeFully(Player player) {
        plugin.getRtpGuiService().markClosing(player);
        player.closeInventory();
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof RtpHolder holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (plugin.getRtpGuiService().consumeNavigating(player)) {
            return;
        }
        if (plugin.getRtpGuiService().consumeClosing(player)) {
            return;
        }
        plugin.getRtpGuiService().stopTracking(player);
        if (holder.view() == RtpHolder.View.OVERWORLD_REGIONS) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getRtpGuiService().openMain(player));
        }
    }
}
