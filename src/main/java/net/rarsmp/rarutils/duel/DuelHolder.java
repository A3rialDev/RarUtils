package net.rarsmp.rarutils.duel;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class DuelHolder implements InventoryHolder {

    public enum View {
        MAIN,
        QUEUE
    }

    private Inventory inventory;
    private final View view;

    public DuelHolder(View view) {
        this.view = view;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public View view() {
        return view;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
