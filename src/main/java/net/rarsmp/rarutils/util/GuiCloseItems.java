package net.rarsmp.rarutils.util;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class GuiCloseItems {

    private GuiCloseItems() {
    }

    public static ItemStack build(RarUtils plugin) {
        ConfigurationSection section = plugin.getCommonGuiConfig().getConfigurationSection("close-item");
        return build(section);
    }

    public static ItemStack build(ConfigurationSection section) {
        if (section == null) {
            return fallback();
        }
        Material material = Material.matchMaterial(section.getString("material", "SKULL_BANNER_PATTERN"));
        if (material == null) {
            material = Material.SKULL_BANNER_PATTERN;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&#FF0000&lClose")));
        List<String> loreLines = section.getStringList("lore");
        if (!loreLines.isEmpty()) {
            meta.lore(TextUtil.parseGuiLoreList(loreLines));
        }
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack fallback() {
        ItemStack item = new ItemStack(Material.SKULL_BANNER_PATTERN);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName("&#FF0000&lClose"));
            item.setItemMeta(meta);
        }
        return item;
    }
}
