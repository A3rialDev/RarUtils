package net.rarsmp.rarutils.punish;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class PunishListHolder implements InventoryHolder {

    private Inventory inventory;

    public PunishType  filterType  = null;
    public boolean     activeOnly  = true;
    public String      search      = null;
    public int         page        = 0;

    @Override public Inventory getInventory() { return inventory; }
    public void setInventory(Inventory inv)   { this.inventory = inv; }
}
