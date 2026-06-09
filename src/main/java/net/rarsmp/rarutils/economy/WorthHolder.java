package net.rarsmp.rarutils.economy;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class WorthHolder implements InventoryHolder {

    private Inventory inventory;
    private int page;
    private WorthSort sort;
    private String searchQuery;

    public WorthHolder(int page, WorthSort sort, String searchQuery) {
        this.page = page;
        this.sort = sort;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public int page() {
        return page;
    }

    public WorthSort sort() {
        return sort;
    }

    public String searchQuery() {
        return searchQuery;
    }
}
