package net.rarsmp.rarutils.spawner;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class SpawnerHolder implements InventoryHolder {

    public enum GuiType {
        MAIN,
        STORAGE,
        CONFIRM_SELL
    }

    private final GuiType type;
    private final String locationKey;
    private final int page;
    private final int contentSlots;
    private Inventory inventory;

    public SpawnerHolder(GuiType type, String locationKey) {
        this(type, locationKey, 0, 0);
    }

    public SpawnerHolder(GuiType type, String locationKey, int page) {
        this(type, locationKey, page, 0);
    }

    public SpawnerHolder(GuiType type, String locationKey, int page, int contentSlots) {
        this.type = type;
        this.locationKey = locationKey;
        this.page = page;
        this.contentSlots = contentSlots;
    }

    public GuiType getType() {
        return type;
    }

    public String getLocationKey() {
        return locationKey;
    }

    public int getPage() {
        return page;
    }

    public int getContentSlots() {
        return contentSlots;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
