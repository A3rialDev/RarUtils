package net.rarsmp.rarutils.chatfilter;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class ChatMonitorHolder implements InventoryHolder {

    private Inventory inventory;
    private final int page;
    private final ChatViolationSort sort;
    private final ChatViolationFilter filter;
    private final String searchQuery;

    public ChatMonitorHolder(int page, ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        this.page = page;
        this.sort = sort;
        this.filter = filter;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public int page() {
        return page;
    }

    public ChatViolationSort sort() {
        return sort;
    }

    public ChatViolationFilter filter() {
        return filter;
    }

    public String searchQuery() {
        return searchQuery;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (inventory == null) {
            throw new IllegalStateException("Inventory not bound");
        }
        return inventory;
    }
}
