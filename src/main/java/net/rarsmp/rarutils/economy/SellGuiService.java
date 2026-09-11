package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class SellGuiService {

    private final RarUtils plugin;

    public SellGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        FileConfiguration config = plugin.getEconomyConfig();
        String title = config.getString("sell.gui.title", "&8Input item to sell");
        int size = config.getInt("sell.gui.size", 45);
        SellHolder holder = new SellHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        player.openInventory(inventory);
    }
}
