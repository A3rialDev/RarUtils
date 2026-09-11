package net.rarsmp.rarutils.bounty;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class BountyHolder implements InventoryHolder {

    private final int page;
    private final String searchQuery;
    private Inventory inventory;

    public BountyHolder(int page, String searchQuery) {
        this.page = page;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
    }

    public int page() {
        return page;
    }

    public String searchQuery() {
        return searchQuery;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
