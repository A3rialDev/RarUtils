package net.rarsmp.rarutils.sus;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public final class SusHolder implements InventoryHolder {

    private final int page;
    private final List<UUID> entries;
    private final List<Integer> contentSlots;
    private Inventory inventory;

    public SusHolder(int page, List<UUID> entries, List<Integer> contentSlots) {
        this.page = page;
        this.entries = List.copyOf(entries);
        this.contentSlots = List.copyOf(contentSlots);
    }

    public int page() {
        return page;
    }

    public List<UUID> entries() {
        return entries;
    }

    public UUID entryAtSlot(int slot) {
        int index = contentSlots.indexOf(slot);
        if (index < 0) {
            return null;
        }
        int absolute = page * contentSlots.size() + index;
        if (absolute < 0 || absolute >= entries.size()) {
            return null;
        }
        return entries.get(absolute);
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
