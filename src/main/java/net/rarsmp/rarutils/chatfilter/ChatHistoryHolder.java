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

    public enum ListSource {
        PLAYER_HISTORY,
        GLOBAL_MONITOR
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
    private final ListSource listSource;

    public ChatHistoryHolder(UUID targetUuid, String targetName, int page, ChatViolationSort sort,
                             ChatViolationFilter filter, String searchQuery) {
        this(targetUuid, targetName, page, sort, filter, searchQuery, View.LIST, -1, ListSource.PLAYER_HISTORY);
    }

    public ChatHistoryHolder(UUID targetUuid, String targetName, int page, ChatViolationSort sort,
                             ChatViolationFilter filter, String searchQuery, ListSource listSource) {
        this(targetUuid, targetName, page, sort, filter, searchQuery, View.LIST, -1, listSource);
    }

    public ChatHistoryHolder(UUID targetUuid, String targetName, int page, ChatViolationSort sort,
                             ChatViolationFilter filter, String searchQuery, View view, int violationId) {
        this(targetUuid, targetName, page, sort, filter, searchQuery, view, violationId, ListSource.PLAYER_HISTORY);
    }

    public ChatHistoryHolder(UUID targetUuid, String targetName, int page, ChatViolationSort sort,
                             ChatViolationFilter filter, String searchQuery, View view, int violationId,
                             ListSource listSource) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.page = page;
        this.sort = sort;
        this.filter = filter;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
        this.view = view;
        this.violationId = violationId;
        this.listSource = listSource == null ? ListSource.PLAYER_HISTORY : listSource;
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

    public ListSource listSource() {
        return listSource;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (inventory == null) {
            throw new IllegalStateException("Inventory not bound");
        }
        return inventory;
    }
}
