package net.rarsmp.rarutils.rtpqueue;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class RtpQueueGuiService {

    private final RarUtils plugin;

    public RtpQueueGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        if (plugin.getRtpGuiService() == null) {
            return;
        }
        FileConfiguration config = plugin.getRtpQueueConfig();
        FileConfiguration rtpConfig = plugin.getRtpConfig();
        int size = rtpConfig.getInt("gui.size", 27);
        String title = config.getString("gui.title", "&8RTP Queue");

        RtpQueueHolder holder = new RtpQueueHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        plugin.getRtpGuiService().decorateRtpQueueInventory(inventory, player);
        plugin.getRtpGuiService().trackRtpQueueViewer(player);
        player.openInventory(inventory);
    }
}
