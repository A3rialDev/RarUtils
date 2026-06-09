package net.rarsmp.rarutils.home;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class HomeHolder implements InventoryHolder {

    public enum GuiType {
        MAIN,
        CONFIRM_CREATE,
        CONFIRM_DELETE
    }

    private final GuiType type;
    private final @Nullable String homeName;
    private final @Nullable UUID targetUuid;
    private final @Nullable String targetName;
    private Inventory inventory;

    public HomeHolder(GuiType type) {
        this(type, null, null, null);
    }

    public HomeHolder(GuiType type, @Nullable String homeName) {
        this(type, homeName, null, null);
    }

    public HomeHolder(GuiType type, @Nullable String homeName, @Nullable UUID targetUuid, @Nullable String targetName) {
        this.type = type;
        this.homeName = homeName;
        this.targetUuid = targetUuid;
        this.targetName = targetName;
    }

    public GuiType getType() {
        return type;
    }

    public @Nullable String getHomeName() {
        return homeName;
    }

    public boolean isAdminView() {
        return targetUuid != null;
    }

    public @Nullable UUID getTargetUuid() {
        return targetUuid;
    }

    public @Nullable String getTargetName() {
        return targetName;
    }

    public UUID resolveOwnerUuid(Player viewer) {
        return targetUuid != null ? targetUuid : viewer.getUniqueId();
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
