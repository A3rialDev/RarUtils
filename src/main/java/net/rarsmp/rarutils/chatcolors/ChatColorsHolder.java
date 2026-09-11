package net.rarsmp.rarutils.chatcolors;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ChatColorsHolder implements InventoryHolder {

    private final int page;
    private Inventory inventory;

    public ChatColorsHolder(int page) {
        this.page = page;
    }

    public int page() {
        return page;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
