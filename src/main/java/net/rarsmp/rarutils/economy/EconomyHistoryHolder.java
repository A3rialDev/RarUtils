package net.rarsmp.rarutils.economy;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public final class EconomyHistoryHolder implements InventoryHolder {

    public final UUID targetUuid;
    public final String targetName;
    public int page;

    private Inventory inventory;

    public EconomyHistoryHolder(UUID targetUuid, String targetName, int page) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.page = page;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
