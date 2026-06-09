package net.rarsmp.rarutils.rtp;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class RtpHolder implements InventoryHolder {

    public enum View {
        MAIN,
        OVERWORLD_REGIONS
    }

    private final View view;
    private Inventory inventory;

    public RtpHolder(View view) {
        this.view = view;
    }

    public View view() {
        return view;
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
