package net.rarsmp.rarutils.warp;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class WarpHolder implements InventoryHolder {

    public enum GuiType {
        MAIN,
        CONFIRM_DELETE
    }

    private Inventory inventory;
    private GuiType type = GuiType.MAIN;
    private boolean deleteMode;
    private String pendingDelete;

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public GuiType getType() {
        return type;
    }

    public void setType(GuiType type) {
        this.type = type;
    }

    public boolean isDeleteMode() {
        return deleteMode;
    }

    public void setDeleteMode(boolean deleteMode) {
        this.deleteMode = deleteMode;
    }

    public String getPendingDelete() {
        return pendingDelete;
    }

    public void setPendingDelete(String pendingDelete) {
        this.pendingDelete = pendingDelete;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
