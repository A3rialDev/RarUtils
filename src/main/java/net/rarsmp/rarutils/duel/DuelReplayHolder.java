package net.rarsmp.rarutils.duel;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class DuelReplayHolder implements InventoryHolder {

    private final String replayId;
    private Inventory inventory;

    public DuelReplayHolder(String replayId) {
        this.replayId = replayId;
    }

    public String replayId() {
        return replayId;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
