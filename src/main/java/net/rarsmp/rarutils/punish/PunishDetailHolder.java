package net.rarsmp.rarutils.punish;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class PunishDetailHolder implements InventoryHolder {

    private Inventory inventory;
    public final Punishment punishment;

    public final PunishListHolder listState;
    public final BanHistoryHolder historyState;

    public PunishDetailHolder(Punishment punishment, PunishListHolder listState) {
        this.punishment = punishment;
        this.listState  = listState;
        this.historyState = null;
    }

    public PunishDetailHolder(Punishment punishment, BanHistoryHolder historyState) {
        this.punishment = punishment;
        this.listState = null;
        this.historyState = historyState;
    }

    public PunishDetailHolder(Punishment punishment) {
        this.punishment = punishment;
        this.listState = null;
        this.historyState = null;
    }

    @Override public Inventory getInventory() { return inventory; }
    public void setInventory(Inventory inv)   { this.inventory = inv; }
}
