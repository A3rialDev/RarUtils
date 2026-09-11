package net.rarsmp.rarutils.shardshop;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ShardshopHolder implements InventoryHolder {

    public enum View {
        MAIN,
        EXCLUSIVE_HUB,
        COSMETIC_HUB,
        CATEGORY,
        PURCHASE
    }

    private Inventory inventory;
    private final View view;
    private final String categoryId;
    private final int page;
    private final String itemId;

    public ShardshopHolder(View view, String categoryId, int page, String itemId) {
        this.view = view;
        this.categoryId = categoryId;
        this.page = Math.max(1, page);
        this.itemId = itemId;
    }

    public static ShardshopHolder main() {
        return new ShardshopHolder(View.MAIN, null, 1, null);
    }

    public static ShardshopHolder exclusiveHub() {
        return new ShardshopHolder(View.EXCLUSIVE_HUB, null, 1, null);
    }

    public static ShardshopHolder cosmeticHub() {
        return new ShardshopHolder(View.COSMETIC_HUB, null, 1, null);
    }

    public static ShardshopHolder category(String categoryId, int page) {
        return new ShardshopHolder(View.CATEGORY, categoryId, page, null);
    }

    public static ShardshopHolder purchase(String categoryId, int page, String itemId) {
        return new ShardshopHolder(View.PURCHASE, categoryId, page, itemId);
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public View view() {
        return view;
    }

    public String categoryId() {
        return categoryId;
    }

    public int page() {
        return page;
    }

    public String itemId() {
        return itemId;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
