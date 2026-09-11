package net.rarsmp.rarutils.guard;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class GuardRegionSettingsHolder implements InventoryHolder {

    public enum GuiType {
        MAIN,
        CUSTOM
    }

    private final String regionId;
    private final GuiType guiType;
    private Inventory inventory;

    public GuardRegionSettingsHolder(String regionId, GuiType guiType) {
        this.regionId = regionId;
        this.guiType = guiType;
    }

    public String regionId() {
        return regionId;
    }

    public GuiType guiType() {
        return guiType;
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
