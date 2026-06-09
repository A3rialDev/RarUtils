package net.rarsmp.rarutils.stats;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class StatsHolder implements InventoryHolder {

    private final UUID targetUuid;
    private Inventory inventory;

    public StatsHolder(UUID targetUuid) {
        this.targetUuid = targetUuid;
    }

    public UUID targetUuid() {
        return targetUuid;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
