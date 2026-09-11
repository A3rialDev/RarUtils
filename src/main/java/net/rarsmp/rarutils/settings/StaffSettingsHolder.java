package net.rarsmp.rarutils.settings;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class StaffSettingsHolder implements InventoryHolder {

    private final int page;
    private final UUID targetUuid;
    private final String targetName;
    private Inventory inventory;

    public StaffSettingsHolder(int page) {
        this(page, null, null);
    }

    public StaffSettingsHolder(int page, @Nullable UUID targetUuid, @Nullable String targetName) {
        this.page = page;
        this.targetUuid = targetUuid;
        this.targetName = targetName;
    }

    public int page() {
        return page;
    }

    public UUID resolveTarget(Player viewer) {
        return targetUuid != null ? targetUuid : viewer.getUniqueId();
    }

    public String resolveTargetName(Player viewer) {
        return targetName != null ? targetName : viewer.getName();
    }

    public boolean editingOther() {
        return targetUuid != null;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        if (inventory == null) {
            throw new IllegalStateException("Inventory not bound");
        }
        return inventory;
    }
}
