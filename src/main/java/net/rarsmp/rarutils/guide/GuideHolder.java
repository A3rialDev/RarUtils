package net.rarsmp.rarutils.guide;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class GuideHolder implements InventoryHolder {

    private final int page;
    private Inventory inventory;

    public GuideHolder(int page) {
        this.page = page;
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
