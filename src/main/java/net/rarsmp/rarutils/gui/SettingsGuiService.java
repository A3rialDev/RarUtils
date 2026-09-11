package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.language.LanguageRenderContext;
import net.rarsmp.rarutils.service.PlayerSettingsService;
import net.rarsmp.rarutils.gui.SettingsGuiItems;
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
import java.util.UUID;

public final class SettingsGuiService {

    private final RarUtils plugin;

    public SettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, null, null, 0);
    }

    public void open(Player player, int page) {
        open(player, null, null, page);
    }

    public void open(Player editor, UUID targetUuid, String targetName, int page) {
        LanguageRenderContext.withViewer(editor, () -> openLocalized(editor, targetUuid, targetName, page));
    }

    private void openLocalized(Player editor, UUID targetUuid, String targetName, int page) {
        FileConfiguration config = plugin.getSettingsConfig();
        int size = config.getInt("gui.size", 54);
        int totalPages = SettingsGuiLayout.totalPages(config);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<String> pageSettings = SettingsGuiLayout.settingsOnPage(config, safePage);

        String titleRaw;
        if (totalPages <= 1) {
            titleRaw = config.getString("gui.single-page-title", "&8Settings");
        } else {
            titleRaw = config.getString("gui.title", "&8Settings &7({page}/{pages})")
                    .replace("{page}", String.valueOf(safePage + 1))
                    .replace("{pages}", String.valueOf(totalPages));
        }
        if (targetUuid != null && targetName != null) {
            titleRaw = "&8Settings: &f" + targetName + " &7({page}/{pages})"
                    .replace("{page}", String.valueOf(safePage + 1))
                    .replace("{pages}", String.valueOf(totalPages));
        }

        SettingsHolder holder = new SettingsHolder(safePage, targetUuid, targetName);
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

    private void putSetting(UUID targetUuid, Inventory inventory, FileConfiguration config, String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        if (section == null) {
            return;
        }

        PlayerSettingsService settings = plugin.getPlayerSettingsService();
        boolean enabled = settings.resolveEnabled(targetUuid, config, settingKey);

        if (mainSlot < 10 || mainSlot > 43 || SettingsGuiLayout.isControlSlot(config, mainSlot)) {
            return;
        }

        if (mainSlot >= 0 && mainSlot < inventory.getSize()) {
            inventory.setItem(mainSlot, SettingsGuiItems.buildToggleSettingItem(section, enabled));
        }
    }

    private void putControls(Inventory inventory, FileConfiguration config, int page, int totalPages) {
        if (page > 0) {
            putControl(inventory, config, "previous-page");
        }
        putControl(inventory, config, "information");
        if (page + 1 < totalPages) {
            putControl(inventory, config, "next-page");
        }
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

    public String displayNameForSetting(String settingKey, boolean enabled) {
        ConfigurationSection section = plugin.getSettingsConfig().getConfigurationSection("settings." + settingKey);
        return SettingsGuiItems.featureLabel(section, enabled);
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
