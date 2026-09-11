package net.rarsmp.rarutils.punish;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class BanListHolder implements InventoryHolder {

    public int page;
    public String search;
    public PunishHistorySort sort;

    public BanListHolder() {
        this.page = 0;
        this.search = null;
        this.sort = PunishHistorySort.NEWEST;
    }

    @Override
    public Inventory getInventory() { return null; }
}
