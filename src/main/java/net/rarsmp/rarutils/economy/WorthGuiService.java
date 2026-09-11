package net.rarsmp.rarutils.economy;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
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

public final class WorthGuiService {

    private final RarUtils plugin;

    public WorthGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page, WorthSort sort, String searchQuery) {
        FileConfiguration config = plugin.getEconomyConfig();
        SellPriceService prices = plugin.getSellPriceService();
        int size = config.getInt("worth.gui.size", 54);
        int pageSize = config.getInt("worth.gui.content-slots", 45);
        String safeSearch = searchQuery == null ? "" : searchQuery;

        List<SellPriceService.PricedMaterial> all = prices.query(safeSearch, sort);
        int totalPages = prices.pageCount(all.size(), pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<SellPriceService.PricedMaterial> pageEntries = prices.page(all, safePage, pageSize);

        WorthHolder holder = new WorthHolder(safePage, sort, safeSearch);
        String searchLabel = safeSearch.isBlank() ? "" : " &#888888[" + safeSearch + "]";
        String titleRaw = config.getString("worth.gui.title", "&#888888&8Item Worth {page}/{pages}")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages))
                .replace("{search}", searchLabel);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < size; i++) {
            inventory.setItem(i, filler);
        }

        for (int i = 0; i < pageEntries.size() && i < pageSize; i++) {
            inventory.setItem(i, buildEntry(config, pageEntries.get(i)));
        }

        addControls(inventory, config, safePage, totalPages, sort, safeSearch);
        player.openInventory(inventory);
    }

    private ItemStack buildEntry(FileConfiguration config, SellPriceService.PricedMaterial priced) {
        ItemStack item = new ItemStack(priced.material());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        String accent = config.getString("worth.gui.accent", "2bfb33");
        String nameTemplate = config.getString("worth.gui.entry-name", "&#{accent}&l{material}");
        String materialLabel = SellPriceService.formatMaterial(priced.material());
        meta.displayName(TextUtil.parseGuiItemName(nameTemplate
                .replace("{accent}", accent)
                .replace("{material}", materialLabel)));

        List<String> template = config.getStringList("worth.gui.entry-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&#888888Item Worth",
                    "&#AAAAAA",
                    "&#{accent}Worth: &#FFFFFF{price}",
                    "&#888888Material: &#AAAAAA{material}"
            );
        }
        List<Component> lore = new ArrayList<>(template.size());
        for (String line : template) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{accent}", accent)
                    .replace("{material}", materialLabel)
                    .replace("{material_id}", materialLabel)
                    .replace("{price}", plugin.getEconomyService().format(priced.price()))));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private void addControls(Inventory inventory, FileConfiguration config, int page, int totalPages,
                             WorthSort sort, String searchQuery) {
        putControl(inventory, config, "previous-page", page > 0, sort, searchQuery);
        putControl(inventory, config, "search", true, sort, searchQuery);
        putControl(inventory, config, "refresh", true, sort, searchQuery);
        putControl(inventory, config, "sort", true, sort, searchQuery);
        putControl(inventory, config, "next-page", page + 1 < totalPages, sort, searchQuery);
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key, boolean enabled,
                            WorthSort sort, String searchQuery) {
        ConfigurationSection section = config.getConfigurationSection("worth.gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildControlItem(section, enabled, sort, searchQuery));
    }

    private ItemStack buildControlItem(ConfigurationSection section, boolean enabled, WorthSort sort, String searchQuery) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&#2bfb33&lControl")));
        List<String> loreLines = enabled
                ? section.getStringList("lore")
                : section.getStringList("disabled-lore");
        if (loreLines.isEmpty()) {
            loreLines = section.getStringList("lore");
        }
        String searchDisplay = searchQuery.isBlank() ? "None" : searchQuery;
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{sort}", sort.label())
                    .replace("{search}", searchDisplay)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
