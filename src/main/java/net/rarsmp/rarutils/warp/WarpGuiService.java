package net.rarsmp.rarutils.warp;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WarpGuiService {

    private final RarUtils plugin;
    private final NamespacedKey warpItemKey;

    public WarpGuiService(RarUtils plugin) {
        this.plugin = plugin;
        this.warpItemKey = new NamespacedKey(plugin, "warp-name");
    }

    public NamespacedKey getWarpItemKey() {
        return warpItemKey;
    }

    public void open(Player player) {
        openMain(player, false);
    }

    public void openMain(Player player, boolean deleteMode) {
        FileConfiguration config = plugin.getWarpsConfig();
        List<Warp> warps = plugin.getWarpService().getWarps().stream()
                .sorted((a, b) -> a.getName().compareTo(b.getName()))
                .toList();

        String titleRaw = config.getString("gui.title", "&8Warp Menu");
        int size = config.getInt("gui.size", 27);
        WarpHolder holder = new WarpHolder();
        holder.setType(WarpHolder.GuiType.MAIN);
        holder.setDeleteMode(deleteMode);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory, config);

        List<Integer> slots = config.getIntegerList("gui.warp-slots");
        ConfigurationSection defaultItem = config.getConfigurationSection("gui.default-item");
        Material material = Material.ENDER_PEARL;
        String nameTemplate = "{color}&l{warp}";
        List<String> loreTemplate = List.of("&7Click to teleport to {warp}");
        if (defaultItem != null) {
            Material parsed = Material.matchMaterial(defaultItem.getString("material", "ENDER_PEARL"));
            if (parsed != null) {
                material = parsed;
            }
            nameTemplate = defaultItem.getString("name", nameTemplate);
            loreTemplate = defaultItem.getStringList("lore");
        }

        int slotIndex = 0;
        for (Warp warp : warps) {
            if (slotIndex >= slots.size()) {
                break;
            }
            int slot = slots.get(slotIndex);
            if (slot < 0 || slot >= inventory.getSize()) {
                slotIndex++;
                continue;
            }
            String color = WarpColorUtil.colorCode(warp.getName());
            inventory.setItem(slot, buildWarpItem(material, warp, color, nameTemplate, loreTemplate, deleteMode, config));
            slotIndex++;
        }

        inventory.setItem(config.getInt("gui.close-slot", 18), GuiCloseItems.build(plugin));

        player.openInventory(inventory);
    }

    public void openConfirmDelete(Player player, String warpName) {
        FileConfiguration config = plugin.getWarpsConfig();
        WarpHolder holder = new WarpHolder();
        holder.setType(WarpHolder.GuiType.CONFIRM_DELETE);
        holder.setPendingDelete(warpName);
        Inventory inventory = Bukkit.createInventory(holder, config.getInt("gui.size", 27),
                TextUtil.parseGuiTitle(config.getString("gui.confirm-title", "&8Delete Warp?")));
        holder.bind(inventory);
        applyFillers(inventory, config);
        inventory.setItem(config.getInt("gui.confirm-yes-slot", 11),
                buildAdminItem(config, "gui.confirm-yes", warpName));
        inventory.setItem(config.getInt("gui.confirm-no-slot", 15),
                buildAdminItem(config, "gui.confirm-no", warpName));
        player.openInventory(inventory);
    }

    public int closeSlot() {
        return plugin.getWarpsConfig().getInt("gui.close-slot", 18);
    }

    public int createSlot() {
        return plugin.getWarpsConfig().getInt("gui.create-slot", 21);
    }

    public int deleteModeSlot() {
        return plugin.getWarpsConfig().getInt("gui.delete-mode-slot", 23);
    }

    public int confirmYesSlot() {
        return plugin.getWarpsConfig().getInt("gui.confirm-yes-slot", 11);
    }

    public int confirmNoSlot() {
        return plugin.getWarpsConfig().getInt("gui.confirm-no-slot", 15);
    }

    private ItemStack buildWarpItem(Material material, Warp warp, String color, String nameTemplate,
                                    List<String> loreTemplate, boolean deleteMode, FileConfiguration config) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.parseGuiItemName(applyTemplate(nameTemplate, warp, color)));
        List<Component> lore = new ArrayList<>();
        for (String line : loreTemplate) {
            lore.add(TextUtil.parseGuiLore(applyTemplate(line, warp, color)));
        }
        if (deleteMode) {
            for (String line : config.getStringList("gui.delete-lore")) {
                lore.add(TextUtil.parseGuiLore(line));
            }
        }
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(warpItemKey, PersistentDataType.STRING, warp.getName().toLowerCase(Locale.ROOT));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildAdminItem(FileConfiguration config, String path, String warpName) {
        ConfigurationSection section = config.getConfigurationSection(path);
        ItemStack item = fromSection(section);
        if (warpName != null && item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            String name = section != null ? section.getString("name", " ") : " ";
            name = name.replace("{warp}", warpName);
            meta.displayName(TextUtil.parseGuiItemName(name));
            List<String> loreLines = section != null ? section.getStringList("lore") : List.of();
            List<Component> lore = new ArrayList<>();
            for (String line : loreLines) {
                lore.add(TextUtil.parseGuiLore(line.replace("{warp}", warpName)));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack fromSection(ConfigurationSection section) {
        if (section == null) {
            return new ItemStack(Material.PAPER);
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", " ")));
        meta.lore(TextUtil.parseGuiLoreList(section.getStringList("lore")));
        item.setItemMeta(meta);
        return item;
    }

    private static String applyTemplate(String template, Warp warp, String color) {
        if (template == null) {
            return "";
        }
        String warpName = warp.getName();
        return template
                .replace("{color}", color)
                .replace("{warp}", warpName)
                .replace("{warp_upper}", warpName.toUpperCase(Locale.ROOT))
                .replace("{warp_lower}", warpName.toLowerCase(Locale.ROOT))
                .replace("{world}", warp.getWorldName());
    }

    private void applyFillers(Inventory inventory, FileConfiguration config) {
        if (!config.getBoolean("gui.fillers.enabled", false)) {
            return;
        }
        Material material = Material.matchMaterial(config.getString("gui.fillers.material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        String name = config.getString("gui.fillers.name", " ");
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        meta.displayName(TextUtil.parseGuiItemName(name));
        filler.setItemMeta(meta);
        GuiUtil.fillEmpty(inventory, filler);
    }
}
