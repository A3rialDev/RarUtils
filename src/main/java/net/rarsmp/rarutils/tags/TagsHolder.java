package net.rarsmp.rarutils.tags;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class TagsHolder implements InventoryHolder {

    public enum View {
        BROWSE,
        FAVORITES
    }

    private Inventory inventory;
    private final View view;
    private final int page;
    private final String search;

    public TagsHolder(View view, int page, String search) {
        this.view = view;
        this.page = Math.max(0, page);
        this.search = search == null ? "" : search;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public View view() {
        return view;
    }

    public int page() {
        return page;
    }

    public String search() {
        return search;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
