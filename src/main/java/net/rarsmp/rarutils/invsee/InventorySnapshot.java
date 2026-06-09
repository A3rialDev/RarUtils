package net.rarsmp.rarutils.invsee;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public record InventorySnapshot(
        long id,
        UUID playerUuid,
        String playerName,
        InventorySnapshotReason reason,
        long timestamp,
        ItemStack[] contents
) {
}
