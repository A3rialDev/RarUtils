package net.rarsmp.rarutils.rtpqueue;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class RtpQueueGuiListener implements Listener {

    private final RarUtils plugin;

    public RtpQueueGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RtpQueueHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        RtpQueueService service = plugin.getRtpQueueService();
        if (service == null || plugin.getRtpGuiService() == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getRtpQueueConfig();

        RtpTargetWorld type = plugin.getRtpGuiService().typeForSlot(event.getSlot(), true);
        if (type == null) {
            return;
        }

        if (!plugin.getRtpWorldToggleService().isEnabled(type)) {
            MessageUtil.sendFeature(player, config, "world-closed", "{world}", type.prettyName());
            return;
        }

        RtpQueueTarget target = new RtpQueueTarget(type, null);
        if (service.isQueuedForWorld(player.getUniqueId(), type)) {
            service.leaveQueue(player);
            player.closeInventory();
            return;
        }
        if (service.isQueued(player.getUniqueId())) {
            MessageUtil.sendFeature(player, config, "already-queued");
            player.closeInventory();
            return;
        }

        service.joinQueue(player, target);
        player.closeInventory();
    }
}
