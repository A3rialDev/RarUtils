package net.rarsmp.rarutils.stats;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class LeaderboardHolder implements InventoryHolder {

    public enum View {
        MAIN,
        CATEGORY
    }

    private final View view;
    private final LeaderboardType type;
    private final int page;
    private final String searchQuery;
    private Inventory inventory;

    public LeaderboardHolder(View view, LeaderboardType type, int page, String searchQuery) {
        this.view = view;
        this.type = type;
        this.page = page;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
    }

    public static LeaderboardHolder main() {
        return new LeaderboardHolder(View.MAIN, null, 0, "");
    }

    public static LeaderboardHolder category(LeaderboardType type, int page, String searchQuery) {
        return new LeaderboardHolder(View.CATEGORY, type, page, searchQuery);
    }

    public View view() {
        return view;
    }

    public LeaderboardType type() {
        return type;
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
