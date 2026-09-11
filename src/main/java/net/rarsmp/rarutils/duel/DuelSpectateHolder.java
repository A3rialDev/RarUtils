package net.rarsmp.rarutils.duel;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class DuelSpectateHolder implements InventoryHolder {

    private final int page;
    private final DuelSpectateSort sort;
    private final String search;
    private Inventory inventory;

    public DuelSpectateHolder(int page, DuelSpectateSort sort, String search) {
        this.page = page;
        this.sort = sort;
        this.search = search == null ? "" : search;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public int page() {
        return page;
    }

    public DuelSpectateSort sort() {
        return sort;
    }

    public String search() {
        return search;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
