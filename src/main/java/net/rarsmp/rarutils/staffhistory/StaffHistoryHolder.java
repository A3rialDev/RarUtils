package net.rarsmp.rarutils.staffhistory;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class StaffHistoryHolder implements InventoryHolder {

    private Inventory inventory;
    private final UUID targetUuid;
    private final String targetName;
    private int page;
    private final StaffHistorySort sort;
    private final StaffHistoryFilter filter;
    private final String searchQuery;

    public StaffHistoryHolder(UUID targetUuid, String targetName, int page, StaffHistorySort sort, StaffHistoryFilter filter, String searchQuery) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.page = page;
        this.sort = sort;
        this.filter = filter;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public UUID targetUuid() {
        return targetUuid;
    }

    public String targetName() {
        return targetName;
    }

    public int page() {
        return page;
    }

    public StaffHistorySort sort() {
        return sort;
    }

    public StaffHistoryFilter filter() {
        return filter;
    }

    public String searchQuery() {
        return searchQuery;
    }
}
