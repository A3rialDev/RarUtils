package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.StaffSettingsService;
import net.rarsmp.rarutils.settings.StaffSettingsHolder;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class StaffSettingsGuiService {

    private final RarUtils plugin;

    public StaffSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        FileConfiguration config = plugin.getStaffSettingsConfig();
        int size = config.getInt("gui.size", 54);
        List<String> pageSettings = config.getStringList("gui.pages");
        int totalPages = Math.max(1, pageSettings.size());
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        String titleRaw = config.getString("gui.title", "&8Staff Settings &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        StaffSettingsHolder holder = new StaffSettingsHolder(safePage);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory);

        if (!pageSettings.isEmpty() && safePage < pageSettings.size()) {
            putSetting(player, inventory, config, pageSettings.get(safePage), 10);
        }

        putControls(inventory, config);
        player.openInventory(inventory);
    }

    private void putSetting(Player player, Inventory inventory, FileConfiguration config, String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        if (section == null) {
            return;
        }

        StaffSettingsService settings = plugin.getStaffSettingsService();
        boolean enabled = settings.isEnabled(player, settingKey);
        int statusOffset = section.getInt("status-offset", 9);
        int statusSlot = mainSlot + statusOffset;

        ConfigurationSection itemSection = section.getConfigurationSection(enabled ? "enabled" : "disabled");
        ConfigurationSection statusSection = section.getConfigurationSection(enabled ? "status-on" : "status-off");
        if (itemSection != null && mainSlot >= 0 && mainSlot < inventory.getSize()) {
            inventory.setItem(mainSlot, buildItem(itemSection));
        }
        if (statusSection != null && statusSlot >= 0 && statusSlot < inventory.getSize()) {
            inventory.setItem(statusSlot, buildItem(statusSection));
        }
    }

    private void putControls(Inventory inventory, FileConfiguration config) {
        putControl(inventory, config, "previous-page");
        putControl(inventory, config, "information");
        putControl(inventory, config, "next-page");
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildItem(
                section.getString("material", "PAPER"),
                section.getString("name", "&fControl"),
                section.getStringList("lore")));
    }

    private ItemStack buildItem(ConfigurationSection section) {
        return buildItem(
                section.getString("material", "PAPER"),
                section.getString("name", ""),
                section.getStringList("lore"));
    }

    private ItemStack buildItem(String materialName, String name, List<String> loreLines) {
        Material material = Material.matchMaterial(materialName == null ? "PAPER" : materialName);
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        String display = name == null ? "" : name;
        meta.displayName(TextUtil.parseGuiItemName(display));
        if (loreLines != null && !loreLines.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(TextUtil.parseGuiLore(line));
            }
            meta.lore(lore);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private void applyFillers(Inventory inventory) {
        ItemStack filler = buildItem("BLACK_STAINED_GLASS_PANE", " ", List.of());
        GuiUtil.applyOutlineFillers(inventory, filler);
    }

    public String settingKeyForPage(int page) {
        List<String> pages = plugin.getStaffSettingsConfig().getStringList("gui.pages");
        if (page < 0 || page >= pages.size()) {
            return null;
        }
        return pages.get(page);
    }

    public int settingStatusSlot(String settingKey) {
        ConfigurationSection section = plugin.getStaffSettingsConfig().getConfigurationSection("settings." + settingKey);
        int main = 10;
        int offset = section != null ? section.getInt("status-offset", 9) : 9;
        return main + offset;
    }
}
