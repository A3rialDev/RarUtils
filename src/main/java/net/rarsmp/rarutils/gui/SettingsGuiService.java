package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.PlayerSettingsService;
import net.rarsmp.rarutils.settings.SettingsHolder;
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

public final class SettingsGuiService {

    private final RarUtils plugin;

    public SettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        FileConfiguration config = plugin.getSettingsConfig();
        int size = config.getInt("gui.size", 54);
        int totalPages = SettingsGuiLayout.totalPages(config);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<String> pageSettings = SettingsGuiLayout.settingsOnPage(config, safePage);

        String titleRaw = config.getString("gui.title", "&8Settings &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        SettingsHolder holder = new SettingsHolder(safePage);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory);

        for (int i = 0; i < pageSettings.size(); i++) {
            int mainSlot = SettingsGuiLayout.mainSlotForIndex(config, i);
            if (mainSlot >= 0) {
                putSetting(player, inventory, config, pageSettings.get(i), mainSlot);
            }
        }

        putControls(inventory, config, safePage, totalPages);
        player.openInventory(inventory);
    }

    private void putSetting(Player player, Inventory inventory, FileConfiguration config, String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        if (section == null) {
            return;
        }

        PlayerSettingsService settings = plugin.getPlayerSettingsService();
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

    private void putControls(Inventory inventory, FileConfiguration config, int page, int totalPages) {
        putControl(inventory, config, "previous-page", page > 0);
        putControl(inventory, config, "information", true);
        putControl(inventory, config, "next-page", page + 1 < totalPages);
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key, boolean enabled) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildControlItem(section));
    }

    private ItemStack buildControlItem(ConfigurationSection section) {
        List<String> loreLines = section.getStringList("lore");
        return buildItem(section.getString("material", "PAPER"), section.getString("name", "&fControl"), loreLines);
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
            meta.lore(TextUtil.parseGuiLoreList(loreLines));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private void applyFillers(Inventory inventory) {
        ItemStack filler = buildItem("BLACK_STAINED_GLASS_PANE", " ", List.of());
        GuiUtil.applyOutlineFillers(inventory, filler);
    }

    public String settingKeyForSlot(int page, int slot) {
        return SettingsGuiLayout.settingKeyForSlot(plugin.getSettingsConfig(), page, slot);
    }

    public String prefixForSetting(String settingKey) {
        FileConfiguration config = plugin.getSettingsConfig();
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        if (section != null && section.contains("prefix")) {
            return TextUtil.normalizePrefix(section.getString("prefix", config.getString("prefix", "&#2ba9fb&lSETTINGS &#888888▶")));
        }
        return TextUtil.normalizePrefix(config.getString("prefix", "&#2ba9fb&lSETTINGS &#888888▶"));
    }
}
