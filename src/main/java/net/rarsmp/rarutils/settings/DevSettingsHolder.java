package net.rarsmp.rarutils.settings;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class DevSettingsHolder implements InventoryHolder {

    private final int page;
    private Inventory inventory;

    public DevSettingsHolder(int page) {
        this.page = page;
    }

    public int page() {
        return page;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (inventory == null) {
            throw new IllegalStateException("Inventory not bound");
        }
        return inventory;
    }
}
