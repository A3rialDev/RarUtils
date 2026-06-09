package net.rarsmp.rarutils.guide;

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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GuideGuiService {

    private final RarUtils plugin;
    private final Map<Integer, List<String>> pageItems = new ConcurrentHashMap<>();

    public GuideGuiService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        pageItems.clear();
        FileConfiguration config = plugin.getGuideConfig();
        ConfigurationSection pages = config.getConfigurationSection("gui.pages");
        if (pages != null) {
            for (String pageKey : pages.getKeys(false)) {
                int page = Integer.parseInt(pageKey);
                pageItems.put(page, pages.getStringList(pageKey));
            }
            return;
        }
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items == null) {
            return;
        }
        List<String> ordered = new ArrayList<>();
        for (String key : items.getKeys(false)) {
            ConfigurationSection section = items.getConfigurationSection(key);
            if (section != null) {
                ordered.add(key);
            }
        }
        List<Integer> slots = pageSlotList(config);
        int perPage = slots.size();
        for (int i = 0; i < ordered.size(); i++) {
            int page = (i / perPage) + 1;
            pageItems.computeIfAbsent(page, ignored -> new ArrayList<>()).add(ordered.get(i));
        }
    }

    public void open(Player player) {
        open(player, 1);
    }

    public void open(Player player, int page) {
        FileConfiguration config = plugin.getGuideConfig();
        int totalPages = Math.max(1, pageItems.size());
        int safePage = Math.max(1, Math.min(page, totalPages));

        String title = config.getString("gui.title", "&8Server Guide")
                .replace("{page}", String.valueOf(safePage))
                .replace("{pages}", String.valueOf(totalPages));

        GuideHolder holder = new GuideHolder(safePage);
        int size = config.getInt("gui.size", 45);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler(config.getString("gui.filler", "BLACK_STAINED_GLASS_PANE")));

        List<Integer> slots = pageSlotList(config);
        List<String> keys = pageItems.getOrDefault(safePage, List.of());
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items != null) {
            for (int i = 0; i < keys.size() && i < slots.size(); i++) {
                ConfigurationSection section = items.getConfigurationSection(keys.get(i));
                if (section == null) {
                    continue;
                }
                int slot = slots.get(i);
                if (slot >= 0 && slot < size) {
                    inventory.setItem(slot, buildItem(section));
                }
            }
        }

        inventory.setItem(config.getInt("gui.prev-slot", 39), navArrow("&#55AAFF&lPrevious Page", true));
        inventory.setItem(config.getInt("gui.next-slot", 41), navArrow("&#55AAFF&lNext Page", false));

        player.openInventory(inventory);
    }

    public int totalPages() {
        return Math.max(1, pageItems.size());
    }

    public String commandForSlot(int page, int slot) {
        FileConfiguration config = plugin.getGuideConfig();
        List<Integer> slots = pageSlotList(config);
        List<String> keys = pageItems.getOrDefault(page, List.of());
        int index = slots.indexOf(slot);
        if (index < 0 || index >= keys.size()) {
            return null;
        }
        ConfigurationSection section = config.getConfigurationSection("gui.items." + keys.get(index));
        if (section == null) {
            return null;
        }
        return section.getString("command");
    }

    public boolean isGuideItemSlot(int page, int slot) {
        List<Integer> slots = pageSlotList(plugin.getGuideConfig());
        List<String> keys = pageItems.getOrDefault(page, List.of());
        int index = slots.indexOf(slot);
        return index >= 0 && index < keys.size();
    }

    private List<Integer> pageSlotList(FileConfiguration config) {
        List<Integer> slots = config.getIntegerList("gui.page-slots");
        if (slots.isEmpty()) {
            slots = List.of(11, 12, 13, 14, 15, 20, 21, 22, 23, 24);
        }
        return slots;
    }

    private ItemStack buildItem(ConfigurationSection section) {
        Material material = Material.matchMaterial(section.getString("material", "BOOK"));
        if (material == null) {
            material = Material.BOOK;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fGuide")));
            List<String> lore = section.getStringList("lore");
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack navArrow(String name, boolean back) {
        return buildItem(Material.ARROW, name, List.of(
                "&8Navigation",
                "&7",
                "&#55AAFFInformation:",
                back ? "&fGo to the previous page" : "&fGo to the next page"));
    }

    private ItemStack buildItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler(String materialName) {
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.BLACK_STAINED_GLASS_PANE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            item.setItemMeta(meta);
        }
        return item;
    }
}
