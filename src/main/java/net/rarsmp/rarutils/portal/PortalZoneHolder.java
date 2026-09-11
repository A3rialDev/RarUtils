package net.rarsmp.rarutils.portal;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class PortalZoneHolder implements InventoryHolder {

    private final String zoneId;
    private Inventory inventory;

    public PortalZoneHolder(String zoneId) {
        this.zoneId = zoneId;
    }

    public String zoneId() {
        return zoneId;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
