package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ShardshopCatalog {

    private static final List<Integer> PAGE_SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34);

    private final Map<String, List<ShardshopItem>> itemsByCategory = new HashMap<>();
    private final Map<String, Map<Integer, ShardshopItem>> itemsBySlot = new HashMap<>();
    private final Map<String, ShardshopItem> itemsByKey = new HashMap<>();
    private final List<String> categoryOrder = new ArrayList<>();
    private final Map<String, Integer> categoryPages = new HashMap<>();
    private final Map<String, String> categoryTitles = new HashMap<>();

    public ShardshopCatalog(RarUtils plugin) {
        reload(plugin.getShardshopConfig());
    }

    public void reload(FileConfiguration config) {
        itemsByCategory.clear();
        itemsBySlot.clear();
        itemsByKey.clear();
        categoryOrder.clear();
        categoryPages.clear();
        categoryTitles.clear();

        ConfigurationSection categories = config.getConfigurationSection("shop-categories");
        if (categories == null) {
            return;
        }
        for (String categoryId : categories.getKeys(false)) {
            categoryOrder.add(categoryId);
            ConfigurationSection category = categories.getConfigurationSection(categoryId);
            if (category == null) {
                continue;
            }
            categoryTitles.put(categoryId, category.getString("title", "&8Shard Shop"));

            List<ShardshopItem> rawItems = new ArrayList<>();
            ConfigurationSection itemSection = category.getConfigurationSection("items");
            if (itemSection != null) {
                for (String itemId : itemSection.getKeys(false)) {
                    ConfigurationSection entry = itemSection.getConfigurationSection(itemId);
                    if (entry == null) {
                        continue;
                    }
                    Material material = Material.matchMaterial(entry.getString("material", "PAPER"));
                    if (material == null) {
                        continue;
                    }
                    long price = Math.max(0L, entry.getLong("price", entry.getInt("price-shards", 0)));
                    String name = entry.getString("name", material.name());
                    String typeRaw = entry.getString("type", "item").toLowerCase(Locale.ROOT);
                    ShardshopItem.Type type = switch (typeRaw) {
                        case "tag" -> ShardshopItem.Type.TAG;
                        case "killeffect", "kill-effect", "kill_effect" -> ShardshopItem.Type.KILL_EFFECT;
                        default -> ShardshopItem.Type.ITEM;
                    };
                    // tagId doubles as the generic cosmetic id (tag id or kill-effect id).
                    String tagId = entry.getString("effect-id", entry.getString("tag-id", itemId));
                    int amount = Math.max(1, entry.getInt("amount", 1));
                    List<String> commands = entry.getStringList("commands");
                    rawItems.add(new ShardshopItem(itemId, categoryId, 1, -1, type, material, price, name, tagId, amount, commands));
                }
            }

            rawItems.sort(Comparator.comparing(ShardshopItem::id));
            List<ShardshopItem> items = new ArrayList<>();
            Map<Integer, ShardshopItem> bySlot = new HashMap<>();
            for (int i = 0; i < rawItems.size(); i++) {
                ShardshopItem raw = rawItems.get(i);
                int page = (i / PAGE_SLOTS.size()) + 1;
                int slot = PAGE_SLOTS.get(i % PAGE_SLOTS.size());
                ShardshopItem item = new ShardshopItem(raw.id(), categoryId, page, slot, raw.type(), raw.material(),
                        raw.price(), raw.displayName(), raw.tagId(), raw.amount(), raw.commands());
                items.add(item);
                itemsByKey.put(categoryId + ":" + item.id(), item);
                bySlot.put(page * 1000 + slot, item);
            }
            int pages = Math.max(1, (rawItems.size() + PAGE_SLOTS.size() - 1) / PAGE_SLOTS.size());
            categoryPages.put(categoryId, pages);
            itemsByCategory.put(categoryId, List.copyOf(items));
            itemsBySlot.put(categoryId, bySlot);
        }
    }

    public List<String> categories() {
        return List.copyOf(categoryOrder);
    }

    public int pages(String categoryId) {
        return categoryPages.getOrDefault(categoryId, 1);
    }

    public String title(String categoryId) {
        return categoryTitles.getOrDefault(categoryId, "&8Shard Shop");
    }

    public Optional<ShardshopItem> item(String categoryId, String itemId) {
        return Optional.ofNullable(itemsByKey.get(categoryId + ":" + itemId));
    }

    public Optional<ShardshopItem> itemAtSlot(String categoryId, int page, int slot) {
        Map<Integer, ShardshopItem> map = itemsBySlot.get(categoryId);
        if (map == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(map.get(page * 1000 + slot));
    }

    /** Maps hotbar keys 1–9 (index 0–8) to the nth shop item on the page, sorted by slot. */
    public Optional<ShardshopItem> itemAtQuickBuyIndex(String categoryId, int page, int index) {
        if (index < 0 || index > 8) {
            return Optional.empty();
        }
        List<ShardshopItem> items = new ArrayList<>(itemsOnPage(categoryId, page));
        items.sort(Comparator.comparingInt(ShardshopItem::slot));
        if (index >= items.size()) {
            return Optional.empty();
        }
        return Optional.of(items.get(index));
    }

    public List<ShardshopItem> itemsOnPage(String categoryId, int page) {
        List<ShardshopItem> all = itemsByCategory.getOrDefault(categoryId, List.of());
        List<ShardshopItem> out = new ArrayList<>();
        for (ShardshopItem item : all) {
            if (item.page() == page) {
                out.add(item);
            }
        }
        return out;
    }
}
