package net.rarsmp.rarutils.quests;

public final class QuestsHolder implements org.bukkit.inventory.InventoryHolder {

    private org.bukkit.inventory.Inventory inventory;
    private final int page;

    public QuestsHolder(int page) {
        this.page = Math.max(0, page);
    }

    public void bind(org.bukkit.inventory.Inventory inventory) {
        this.inventory = inventory;
    }

    public int page() {
        return page;
    }

    @Override
    public org.bukkit.inventory.Inventory getInventory() {
        return inventory;
    }
}
