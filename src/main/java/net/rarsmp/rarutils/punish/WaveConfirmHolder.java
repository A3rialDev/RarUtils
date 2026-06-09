package net.rarsmp.rarutils.punish;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class WaveConfirmHolder implements InventoryHolder {

    public enum WaveType { UNBAN, UNMUTE }

    public final WaveType waveType;

    public WaveConfirmHolder(WaveType type) { this.waveType = type; }

    @Override
    public Inventory getInventory() { return null; }
}
