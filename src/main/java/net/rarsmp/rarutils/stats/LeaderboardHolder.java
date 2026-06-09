package net.rarsmp.rarutils.stats;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class LeaderboardHolder implements InventoryHolder {

    private final LeaderboardType type;
    private final int page;
    private Inventory inventory;

    public LeaderboardHolder(LeaderboardType type, int page) {
        this.type = type;
        this.page = page;
    }

    public LeaderboardType type() {
        return type;
    }

    public int page() {
        return page;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
