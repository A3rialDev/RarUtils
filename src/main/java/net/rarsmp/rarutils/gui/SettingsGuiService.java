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
        List<String> pageSettings = config.getStringList("gui.pages");
        int totalPages = Math.max(1, pageSettings.size());
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        String titleRaw = config.getString("gui.title", "&8Settings &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        SettingsHolder holder = new SettingsHolder(safePage);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory);

        if (!pageSettings.isEmpty() && safePage < pageSettings.size()) {
            putSetting(player, inventory, config, pageSettings.get(safePage), 10);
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
        List<String> pages = plugin.getSettingsConfig().getStringList("gui.pages");
        if (page < 0 || page >= pages.size()) {
            return null;
        }
        return pages.get(page);
    }

    public int settingMainSlot(String settingKey) {
        List<Integer> slots = plugin.getSettingsConfig().getIntegerList("gui.settings-slots");
        if (slots.isEmpty()) {
            return 10;
        }
        return slots.get(0);
    }

    public int settingStatusSlot(String settingKey) {
        ConfigurationSection section = plugin.getSettingsConfig().getConfigurationSection("settings." + settingKey);
        int main = settingMainSlot(settingKey);
        int offset = section != null ? section.getInt("status-offset", 9) : 9;
        return main + offset;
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
