package net.rarsmp.rarutils.tpa;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class TpaGuiHolder implements InventoryHolder {

    public enum GuiType {
        SEND,
        ACCEPT
    }

    private final GuiType guiType;
    private final @Nullable String requestId;
    private final @Nullable UUID targetUuid;
    private final @Nullable String targetName;
    private final @Nullable TpaType sendType;

    public TpaGuiHolder(GuiType guiType, @Nullable String requestId, @Nullable UUID targetUuid,
                        @Nullable String targetName, @Nullable TpaType sendType) {
        this.guiType = guiType;
        this.requestId = requestId;
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.sendType = sendType;
    }

    public GuiType getGuiType() {
        return guiType;
    }

    public @Nullable String getRequestId() {
        return requestId;
    }

    public @Nullable UUID getTargetUuid() {
        return targetUuid;
    }

    public @Nullable String getTargetName() {
        return targetName;
    }

    public TpaType getSendType() {
        return sendType != null ? sendType : TpaType.TPA;
    }

    @Override
    public @NotNull Inventory getInventory() {
        throw new UnsupportedOperationException();
    }
}
