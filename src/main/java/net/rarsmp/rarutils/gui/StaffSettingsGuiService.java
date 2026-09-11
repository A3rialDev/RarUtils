package net.rarsmp.rarutils.gui;

import net.rarsmp.rarutils.RarUtils;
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

import java.util.List;
import java.util.UUID;

public final class StaffSettingsGuiService {

    private final RarUtils plugin;

    public StaffSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, null, null, 0);
    }

    public void open(Player player, int page) {
        open(player, null, null, page);
    }

    public void open(Player editor, UUID targetUuid, String targetName, int page) {
        FileConfiguration config = plugin.getStaffSettingsConfig();
        int size = config.getInt("gui.size", 27);
        int totalPages = SettingsGuiLayout.totalPages(config);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<String> pageSettings = SettingsGuiLayout.settingsOnPage(config, safePage);

        String titleRaw = totalPages <= 1
                ? config.getString("gui.single-page-title", "&8Staff Settings")
                : config.getString("gui.title", "&8Staff Settings &7({page}/{pages})")
                        .replace("{page}", String.valueOf(safePage + 1))
                        .replace("{pages}", String.valueOf(totalPages));
        if (targetUuid != null && targetName != null) {
            titleRaw = config.getString("gui.other-title", "&8Staff Settings: &f{player} &7({page}/{pages})")
                    .replace("{player}", targetName)
                    .replace("{page}", String.valueOf(safePage + 1))
                    .replace("{pages}", String.valueOf(totalPages));
        }

        net.rarsmp.rarutils.settings.StaffSettingsHolder holder =
                new net.rarsmp.rarutils.settings.StaffSettingsHolder(safePage, targetUuid, targetName);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory);

        UUID settingsUuid = targetUuid != null ? targetUuid : editor.getUniqueId();
        for (int i = 0; i < pageSettings.size(); i++) {
            int mainSlot = SettingsGuiLayout.mainSlotForIndex(config, i);
            if (mainSlot >= 0) {
                putSetting(settingsUuid, inventory, config, pageSettings.get(i), mainSlot);
            }
        }

        putControls(inventory, config, safePage, totalPages);
        editor.openInventory(inventory);
    }

    public String settingKeyForSlot(int page, int slot) {
        return SettingsGuiLayout.settingKeyForSlot(plugin.getStaffSettingsConfig(), page, slot);
    }

    private void putSetting(UUID targetUuid, Inventory inventory, FileConfiguration config,
                            String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        if (section == null) {
            return;
        }
        if (mainSlot < 9 || mainSlot > 25 || SettingsGuiLayout.isControlSlot(config, mainSlot)) {
            return;
        }
        boolean enabled = plugin.getStaffSettingsService().isEnabled(targetUuid, settingKey);
        if (mainSlot >= 0 && mainSlot < inventory.getSize()) {
            inventory.setItem(mainSlot, SettingsGuiItems.buildToggleSettingItem(section, enabled));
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
        if (!enabled && ("previous-page".equals(key) || "next-page".equals(key))) {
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
        meta.displayName(TextUtil.parseGuiItemName(name == null ? "" : name));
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
}
