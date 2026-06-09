package net.rarsmp.rarutils.chatfilter;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class ChatHistoryHolder implements InventoryHolder {

    public enum View {
        LIST,
        DETAIL
    }

    private Inventory inventory;
    private final UUID targetUuid;
    private final String targetName;
    private final int page;
    private final ChatViolationSort sort;
    private final ChatViolationFilter filter;
    private final String searchQuery;
    private final View view;
    private final int violationId;

    public ChatHistoryHolder(UUID targetUuid, String targetName, int page, ChatViolationSort sort,
                             ChatViolationFilter filter, String searchQuery) {
        this(targetUuid, targetName, page, sort, filter, searchQuery, View.LIST, -1);
    }

    public ChatHistoryHolder(UUID targetUuid, String targetName, int page, ChatViolationSort sort,
                             ChatViolationFilter filter, String searchQuery, View view, int violationId) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.page = page;
        this.sort = sort;
        this.filter = filter;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
        this.view = view;
        this.violationId = violationId;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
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

    public ChatViolationSort sort() {
        return sort;
    }

    public ChatViolationFilter filter() {
        return filter;
    }

    public String searchQuery() {
        return searchQuery;
    }

    public View view() {
        return view;
    }

    public int violationId() {
        return violationId;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (inventory == null) {
            throw new IllegalStateException("Inventory not bound");
        }
        return inventory;
    }
}
