package net.rarsmp.rarutils.killeffects;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class KillEffectsHolder implements InventoryHolder {

    private Inventory inventory;
    private final int page;

    public KillEffectsHolder(int page) {
        this.page = Math.max(0, page);
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public int page() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
