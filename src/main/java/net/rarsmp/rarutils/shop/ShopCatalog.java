package net.rarsmp.rarutils.shop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ShopCatalog {

    private static final List<Integer> PAGE_SLOTS = List.of(11, 12, 13, 14, 15, 20, 21, 22, 23, 24);

    private final Map<String, List<ShopItem>> itemsByCategory = new HashMap<>();
    private final Map<String, Map<Integer, ShopItem>> itemsByCategorySlot = new HashMap<>();
    private final Map<String, ShopItem> itemsByKey = new HashMap<>();
    private final List<String> categoryOrder = new ArrayList<>();
    private final Map<String, Integer> categoryPages = new HashMap<>();
    private final Map<String, Integer> categorySizes = new HashMap<>();
    private final Map<String, String> categoryTitles = new HashMap<>();

    public ShopCatalog(RarUtils plugin) {
        reload(plugin.getShopConfig());
    }

    public void reload(FileConfiguration config) {
        itemsByCategory.clear();
        itemsByCategorySlot.clear();
        itemsByKey.clear();
        categoryOrder.clear();
        categoryPages.clear();
        categorySizes.clear();
        categoryTitles.clear();

        ConfigurationSection categories = config.getConfigurationSection("categories");
        if (categories == null) {
            return;
        }
        for (String categoryId : categories.getKeys(false)) {
            categoryOrder.add(categoryId);
            ConfigurationSection category = categories.getConfigurationSection(categoryId);
            if (category == null) {
                continue;
            }
            categorySizes.put(categoryId, category.getInt("size", 36));
            categoryTitles.put(categoryId, category.getString("title", "&8Shop"));

            List<ShopItem> rawItems = new ArrayList<>();
            ConfigurationSection itemSection = category.getConfigurationSection("items");
            if (itemSection != null) {
                for (String itemId : itemSection.getKeys(false)) {
                    ConfigurationSection entry = itemSection.getConfigurationSection(itemId);
                    if (entry == null) {
                        continue;
                    }
                    Material material = Material.matchMaterial(entry.getString("material", "STONE"));
                    if (material == null) {
                        continue;
                    }
                    int page = entry.getInt("page", 1);
                    int slot = entry.getInt("slot", -1);
                    double price = entry.getDouble("price", 0);
                    int maxQuantity = resolveMaxQuantity(material, entry);
                    String name = entry.getString("name", material.name());
                    rawItems.add(new ShopItem(itemId, categoryId, page, slot, material, price, maxQuantity, name));
                }
            }

            rawItems.sort(Comparator.comparingInt(ShopItem::page).thenComparingInt(ShopItem::slot));
            List<ShopItem> items = new ArrayList<>();
            Map<Integer, ShopItem> bySlot = new HashMap<>();
            for (int i = 0; i < rawItems.size(); i++) {
                ShopItem raw = rawItems.get(i);
                int page = (i / PAGE_SLOTS.size()) + 1;
                int slot = PAGE_SLOTS.get(i % PAGE_SLOTS.size());
                ShopItem item = new ShopItem(raw.id(), categoryId, page, slot, raw.material(),
                        raw.price(), raw.maxQuantity(), raw.displayName());
                items.add(item);
                itemsByKey.put(categoryId + ":" + item.id(), item);
                bySlot.put(slotKey(page, slot), item);
            }
            int pages = Math.max(1, (rawItems.size() + PAGE_SLOTS.size() - 1) / PAGE_SLOTS.size());
            categoryPages.put(categoryId, pages);
            if (pages > 1 && categorySizes.get(categoryId) < 54) {
                categorySizes.put(categoryId, 54);
            }
            itemsByCategory.put(categoryId, List.copyOf(items));
            itemsByCategorySlot.put(categoryId, bySlot);
        }
    }

    private static int slotKey(int page, int slot) {
        return page * 100 + slot;
    }

    /**
     * Pearls and other 16-stack items cap at their vanilla stack size.
     * Blocks, crystals, and normal stackables allow buying up to 64 per quantity.
     */
    private static int resolveMaxQuantity(Material material, ConfigurationSection entry) {
        if (entry.contains("max-quantity")) {
            return Math.max(1, entry.getInt("max-quantity"));
        }
        int vanillaStack = material.getMaxStackSize();
        if (vanillaStack <= 16) {
            return vanillaStack;
        }
        return 64;
    }

    public List<String> categoryIds() {
        return Collections.unmodifiableList(categoryOrder);
    }

    public int pages(String categoryId) {
        return categoryPages.getOrDefault(categoryId, 1);
    }

    public int size(String categoryId) {
        return categorySizes.getOrDefault(categoryId, 36);
    }

    public String title(String categoryId) {
        return categoryTitles.getOrDefault(categoryId, "&8Shop");
    }

    public List<ShopItem> itemsOnPage(String categoryId, int page) {
        List<ShopItem> all = itemsByCategory.getOrDefault(categoryId, List.of());
        List<ShopItem> filtered = new ArrayList<>();
        for (ShopItem item : all) {
            if (item.page() == page) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    public Optional<ShopItem> itemAtSlot(String categoryId, int page, int slot) {
        ShopItem item = itemsByCategorySlot.getOrDefault(categoryId, Map.of()).get(slotKey(page, slot));
        return Optional.ofNullable(item);
    }

    /** Maps hotbar keys 1–9 (index 0–8) to the nth shop item on the page, sorted by slot. */
    public Optional<ShopItem> itemAtQuickBuyIndex(String categoryId, int page, int index) {
        if (index < 0 || index > 8) {
            return Optional.empty();
        }
        List<ShopItem> items = new ArrayList<>(itemsOnPage(categoryId, page));
        items.sort(Comparator.comparingInt(ShopItem::slot));
        if (index >= items.size()) {
            return Optional.empty();
        }
        return Optional.of(items.get(index));
    }

    public Optional<ShopItem> item(String categoryId, String itemId) {
        return Optional.ofNullable(itemsByKey.get(categoryId + ":" + itemId));
    }

    public String prettyItemName(ShopItem item) {
        String raw = item.displayName();
        if (raw.contains("&") || raw.contains("#")) {
            return raw;
        }
        return "&#FF8900&l" + capitalize(raw.replace('_', ' '));
    }

    private static String capitalize(String input) {
        StringBuilder out = new StringBuilder();
        for (String word : input.toLowerCase(Locale.ROOT).split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
