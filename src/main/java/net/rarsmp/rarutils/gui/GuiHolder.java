package net.rarsmp.rarutils.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public enum GuiHolder implements InventoryHolder {
    MEDIA,
    RULES,
    STORE,
    RANKS,
    LINKS;

    @Override
    public @NotNull Inventory getInventory() {
        throw new UnsupportedOperationException();
    }
}
