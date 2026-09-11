package net.rarsmp.rarutils.invsee;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public final class InvSeeGuiService {

    private final RarUtils plugin;

    public InvSeeGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, Player target) {
        FileConfiguration config = plugin.getInvSeeConfig();
        String title = config.getString("invsee.gui.title", "&8{player} inventory")
                .replace("{player}", target.getName());

        InvSeeHolder holder = new InvSeeHolder(target.getUniqueId(), target.getName());
        Inventory inventory = Bukkit.createInventory(holder, PlayerInventoryLayout.GUI_SIZE, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        PlayerInventoryLayout.copyToGui(PlayerInventoryLayout.capture(target), inventory);
        applyFillers(inventory, config);

        viewer.openInventory(inventory);
    }

    private void applyFillers(Inventory inventory, FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("invsee.gui.filler-material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            filler.setItemMeta(meta);
        }
        for (int slot = PlayerInventoryLayout.FILLER_START; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }
}
