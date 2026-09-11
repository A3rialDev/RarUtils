package net.rarsmp.rarutils.rewards;

public final class RewardsHolder implements org.bukkit.inventory.InventoryHolder {

    public enum View {
        MAIN,
        CATEGORY
    }

    private org.bukkit.inventory.Inventory inventory;
    private final View view;
    private final String categoryId;
    private final int page;

    public RewardsHolder(View view, String categoryId, int page) {
        this.view = view;
        this.categoryId = categoryId == null ? "" : categoryId;
        this.page = Math.max(0, page);
    }

    public void bind(org.bukkit.inventory.Inventory inventory) {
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

    @Override
    public org.bukkit.inventory.Inventory getInventory() {
        return inventory;
    }
}
