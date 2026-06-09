package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.AdminSettingsService;
import net.rarsmp.rarutils.settings.AdminSettingsHolder;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AdminSettingsGuiService {

    private final RarUtils plugin;

    public AdminSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        FileConfiguration config = plugin.getAdminSettingsConfig();
        int size = config.getInt("gui.size", 45);
        String titleRaw = config.getString("gui.title", "&8Admin Settings");

        AdminSettingsHolder holder = new AdminSettingsHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory);

        for (String settingKey : config.getStringList("gui.settings-order")) {
            ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
            if (section == null) {
                continue;
            }
            putSetting(player, inventory, section, settingKey);
        }

        putInformation(inventory, config);
        player.openInventory(inventory);
    }

    public Map<Integer, String> statusSlots() {
        FileConfiguration config = plugin.getAdminSettingsConfig();
        Map<Integer, String> slots = new HashMap<>();
        for (String settingKey : config.getStringList("gui.settings-order")) {
            ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
            if (section == null) {
                continue;
            }
            int mainSlot = section.getInt("slot", -1);
            int statusSlot = mainSlot + section.getInt("status-offset", 9);
            if (statusSlot >= 0) {
                slots.put(statusSlot, settingKey);
            }
        }
        return slots;
    }

    public int informationSlot() {
        ConfigurationSection section = plugin.getAdminSettingsConfig().getConfigurationSection("gui.controls.information");
        return section != null ? section.getInt("slot", 40) : 40;
    }

    private void putSetting(Player player, Inventory inventory, ConfigurationSection section, String settingKey) {
        AdminSettingsService settings = plugin.getAdminSettingsService();
        boolean enabled = settings.isEnabled(player, settingKey);
        int mainSlot = section.getInt("slot", -1);
        int statusSlot = mainSlot + section.getInt("status-offset", 9);

        ConfigurationSection itemSection = section.getConfigurationSection(enabled ? "enabled" : "disabled");
        ConfigurationSection statusSection = section.getConfigurationSection(enabled ? "status-on" : "status-off");
        if (itemSection != null && mainSlot >= 0 && mainSlot < inventory.getSize()) {
            inventory.setItem(mainSlot, buildItem(itemSection));
        }
        if (statusSection != null && statusSlot >= 0 && statusSlot < inventory.getSize()) {
            inventory.setItem(statusSlot, buildItem(statusSection));
        }
    }

    private void putInformation(Inventory inventory, FileConfiguration config) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls.information");
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", 40);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildItem(section));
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
}


