package net.rarsmp.rarutils.crate.effects;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class CrateSettingsHolder implements InventoryHolder {

    private final String crateId;
    private Inventory inventory;

    public CrateSettingsHolder(String crateId) {
        this.crateId = crateId;
    }

    public String crateId() {
        return crateId;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
