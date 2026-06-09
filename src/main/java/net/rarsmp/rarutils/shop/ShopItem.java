package net.rarsmp.rarutils.shop;

import org.bukkit.Material;

public final class ShopItem {

    private final String id;
    private final String categoryId;
    private final int page;
    private final int slot;
    private final Material material;
    private final double price;
    private final int maxQuantity;
    private final String displayName;

    public ShopItem(String id, String categoryId, int page, int slot, Material material,
                    double price, int maxQuantity, String displayName) {
        this.id = id;
        this.categoryId = categoryId;
        this.page = page;
        this.slot = slot;
        this.material = material;
        this.price = price;
        this.maxQuantity = maxQuantity;
        this.displayName = displayName;
    }

    public String id() {
        return id;
    }

    public String categoryId() {
        return categoryId;
    }

    public int page() {
        return page;
    }

    public int slot() {
        return slot;
    }

    public Material material() {
        return material;
    }

    public double price() {
        return price;
    }

    public int maxQuantity() {
        return maxQuantity;
    }

    public String displayName() {
        return displayName;
    }

    public double totalPrice(int quantity, int stackMultiplier) {
        return price * quantity * stackMultiplier;
    }
}
