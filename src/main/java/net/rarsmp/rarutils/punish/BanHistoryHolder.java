package net.rarsmp.rarutils.punish;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public class BanHistoryHolder implements InventoryHolder {

    public final UUID       playerUuid;
    public final String     playerName;
    public final PunishType type;
    public       int        page;
    public       String     search;
    public       PunishHistorySort sort;
    public final UUID       returnChatTargetUuid;
    public final String     returnChatTargetName;
    public final int        returnChatPage;

    public BanHistoryHolder(UUID playerUuid, String playerName, PunishType type) {
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.type       = type;
        this.page       = 0;
        this.search     = null;
        this.sort       = PunishHistorySort.NEWEST;
        this.returnChatTargetUuid = null;
        this.returnChatTargetName = null;
        this.returnChatPage = 0;
    }

    public BanHistoryHolder(UUID playerUuid, String playerName, PunishType type,
                            UUID returnChatTargetUuid, String returnChatTargetName, int returnChatPage) {
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.type       = type;
        this.page       = 0;
        this.search     = null;
        this.sort       = PunishHistorySort.NEWEST;
        this.returnChatTargetUuid = returnChatTargetUuid;
        this.returnChatTargetName = returnChatTargetName;
        this.returnChatPage = Math.max(0, returnChatPage);
    }

    @Override
    public Inventory getInventory() { return null; }
}
