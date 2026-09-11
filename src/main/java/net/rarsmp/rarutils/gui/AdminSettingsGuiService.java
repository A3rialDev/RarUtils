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
import java.util.List;
import java.util.UUID;

public final class AdminSettingsGuiService {

    private final RarUtils plugin;

    public AdminSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        open(player, null, null, 0);
    }

    public void open(Player player, int page) {
        open(player, null, null, page);
    }

    public void open(Player editor, UUID targetUuid, String targetName, int page) {
        FileConfiguration config = plugin.getAdminSettingsConfig();
        int size = config.getInt("gui.size", 54);
        int totalPages = SettingsGuiLayout.totalPages(config);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<String> pageSettings = SettingsGuiLayout.settingsOnPage(config, safePage);

        String titleRaw = config.getString("gui.title", "&8Admin Settings &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));
        if (targetUuid != null && targetName != null) {
            titleRaw = "&8Admin Settings: &f" + targetName + " &7({page}/{pages})"
                    .replace("{page}", String.valueOf(safePage + 1))
                    .replace("{pages}", String.valueOf(totalPages));
        }

        AdminSettingsHolder holder = new AdminSettingsHolder(safePage, targetUuid, targetName);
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
        putNpcCountControl(inventory, config);
        editor.openInventory(inventory);
    }

    /** Fixed slot showing the server-wide spoof NPC cap; clicks adjust it (handled in the listener). */
    public static final int NPC_COUNT_SLOT = 49;

    private void putNpcCountControl(Inventory inventory, FileConfiguration config) {
        if (NPC_COUNT_SLOT < 0 || NPC_COUNT_SLOT >= inventory.getSize()) {
            return;
        }
        int value = plugin.getSpoofPlayerService() != null ? plugin.getSpoofPlayerService().getNpcMax() : 0;
        List<String> lore = new ArrayList<>();
        lore.add("&8Spoof");
        lore.add("&7");
        lore.add("&#55a3ffInformation:");
        lore.add("&fCurrent NPC cap: &#55a3ff" + value);
        lore.add("&fHow many fake players show online");
        lore.add("&7");
        lore.add("&#b5ff00Left-click &7+5   &#FF5555Right-click &7-5");
        lore.add("&#b5ff00Shift-click &7for ±25");
        inventory.setItem(NPC_COUNT_SLOT, buildItem(
                "PLAYER_HEAD", "&#55a3ff&lVisible NPCs: &f" + value, lore));
    }

    public String settingKeyForSlot(int page, int slot) {
        return SettingsGuiLayout.settingKeyForSlot(plugin.getAdminSettingsConfig(), page, slot);
    }

    private void putSetting(UUID targetUuid, Inventory inventory, FileConfiguration config, String settingKey, int mainSlot) {
        ConfigurationSection section = config.getConfigurationSection("settings." + settingKey);
        if (section == null) {
            return;
        }

        AdminSettingsService settings = plugin.getAdminSettingsService();
        boolean enabled = settings.isEnabled(targetUuid, settingKey);

        if (mainSlot < 9 || mainSlot > 25 || SettingsGuiLayout.isControlSlot(config, mainSlot)) {
            return;
        }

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
