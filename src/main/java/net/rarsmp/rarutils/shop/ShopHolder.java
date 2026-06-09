package net.rarsmp.rarutils.shop;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ShopHolder implements InventoryHolder {

    public enum View {
        MAIN,
        CATEGORY,
        PURCHASE,
        STACK_SELECT
    }

    private Inventory inventory;
    private final View view;
    private final String categoryId;
    private final int page;
    private final String itemId;
    private final int quantity;
    private final int stackMultiplier;

    public ShopHolder(View view) {
        this(view, null, 0, null, 1, 1);
    }

    public ShopHolder(View view, @Nullable String categoryId, int page) {
        this(view, categoryId, page, null, 1, 1);
    }

    public ShopHolder(View view, @Nullable String categoryId, int page,
                      @Nullable String itemId, int quantity, int stackMultiplier) {
        this.view = view;
        this.categoryId = categoryId;
        this.page = page;
        this.itemId = itemId;
        this.quantity = quantity;
        this.stackMultiplier = stackMultiplier;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public View view() {
        return view;
    }

    @Nullable
    public String categoryId() {
        return categoryId;
    }

    public int page() {
        return page;
    }

    @Nullable
    public String itemId() {
        return itemId;
    }

    public int quantity() {
        return quantity;
    }

    public int stackMultiplier() {
        return stackMultiplier;
    }

    public ShopHolder withPurchase(@Nullable String itemId, int quantity, int stackMultiplier) {
        return new ShopHolder(view, categoryId, page, itemId, quantity, stackMultiplier);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
