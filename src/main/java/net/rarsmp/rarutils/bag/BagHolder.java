package net.rarsmp.rarutils.bag;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/** Marks a staff/admin bag inventory and remembers which bag it is (for ESC-back). */
public final class BagHolder implements InventoryHolder {

    private final String bagKey;
    private Inventory inventory;

    public BagHolder(String bagKey) {
        this.bagKey = bagKey;
    }

    public String bagKey() {
        return bagKey;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
