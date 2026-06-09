package net.rarsmp.rarutils.punish;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class BanListHolder implements InventoryHolder {

    public int page;

    public BanListHolder() { this.page = 0; }

    @Override
    public Inventory getInventory() { return null; }
}
