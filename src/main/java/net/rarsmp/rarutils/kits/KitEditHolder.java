package net.rarsmp.rarutils.kits;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class KitEditHolder implements InventoryHolder {

    private final String kitId;

    public KitEditHolder(String kitId) {
        this.kitId = kitId;
    }

    public String getKitId() { return kitId; }

    @Override
    public @NotNull Inventory getInventory() {
        throw new UnsupportedOperationException();
    }
}
