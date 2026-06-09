package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatMonitorHolder;
import net.rarsmp.rarutils.chatfilter.ChatViolation;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.service.ChatFilterService;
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

public final class ChatMonitorGuiService {

    private final RarUtils plugin;
    private final ChatHistoryGuiService historyGui;

    public ChatMonitorGuiService(RarUtils plugin, ChatHistoryGuiService historyGui) {
        this.plugin = plugin;
        this.historyGui = historyGui;
    }

    public void open(Player viewer, int page, ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection gui = config.getConfigurationSection("gui.monitor");
        if (gui == null) {
            return;
        }

        ChatFilterService service = plugin.getChatFilterService();
        String safeSearch = searchQuery == null ? "" : searchQuery;
        int pageSize = gui.getInt("content-slots", 45);
        List<ChatViolation> all = service.queryMonitor(sort, filter, safeSearch);
        int totalPages = service.pageCount(all.size(), pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<ChatViolation> pageEntries = service.page(all, safePage, pageSize);

        String searchLabel = safeSearch.isBlank() ? "" : " &7[" + safeSearch + "]";
        String titleRaw = gui.getString("title", "&8Chat monitor {page}/{pages}")
                .replace("{search}", searchLabel)
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        ChatMonitorHolder holder = new ChatMonitorHolder(safePage, sort, filter, safeSearch);
        Inventory inventory = Bukkit.createInventory(holder, gui.getInt("size", 54), TextUtil.parse(titleRaw));
        holder.bind(inventory);

        fill(inventory);
        ConfigurationSection itemSection = gui.getConfigurationSection("item");
        for (int index = 0; index < pageEntries.size() && index < pageSize; index++) {
            inventory.setItem(index, historyGui.buildViolationItem(itemSection, pageEntries.get(index), true));
        }
        addControls(inventory, gui, safePage, totalPages, sort, filter, safeSearch);
        viewer.openInventory(inventory);
    }

    private void addControls(Inventory inventory, ConfigurationSection gui, int page, int totalPages,
                             ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        putControl(inventory, gui, "previous-page", page > 0, sort, filter, searchQuery);
        putControl(inventory, gui, "filter", true, sort, filter, searchQuery);
        putControl(inventory, gui, "search", true, sort, filter, searchQuery);
        putControl(inventory, gui, "refresh", true, sort, filter, searchQuery);
        putControl(inventory, gui, "sort", true, sort, filter, searchQuery);
        putControl(inventory, gui, "next-page", page + 1 < totalPages, sort, filter, searchQuery);
    }

    private void putControl(Inventory inventory, ConfigurationSection gui, String key, boolean enabled,
                            ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        ConfigurationSection section = gui.getConfigurationSection("controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildControlItem(section, enabled, sort, filter, searchQuery));
    }

    private ItemStack buildControlItem(ConfigurationSection section, boolean enabled, ChatViolationSort sort,
                                       ChatViolationFilter filter, String searchQuery) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fControl")));
        List<String> loreLines = enabled ? section.getStringList("lore") : section.getStringList("disabled-lore");
        if (loreLines.isEmpty()) {
            loreLines = section.getStringList("lore");
        }
        String searchDisplay = searchQuery.isBlank() ? "None" : searchQuery;
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{sort}", sort.displayName())
                    .replace("{filter}", filter.displayName())
                    .replace("{search}", searchDisplay)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private void fill(Inventory inventory) {
        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }

    private ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
