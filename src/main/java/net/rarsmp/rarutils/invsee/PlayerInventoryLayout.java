package net.rarsmp.rarutils.invsee;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class PlayerInventoryLayout {

    public static final int GUI_SIZE = 54;
    public static final int MAPPED_SLOTS = 41;
    public static final int FILLER_START = 41;
    public static final int STORAGE_SLOTS = 36;

    private static final int[] PLAYER_TO_GUI = buildPlayerToGui();
    private static final int[] GUI_TO_PLAYER = buildGuiToPlayer();

    private PlayerInventoryLayout() {
    }

    public static int guiToPlayer(int guiSlot) {
        if (guiSlot < 0 || guiSlot >= MAPPED_SLOTS) {
            return -1;
        }
        return GUI_TO_PLAYER[guiSlot];
    }

    public static int playerToGui(int playerSlot) {
        if (playerSlot < 0 || playerSlot >= MAPPED_SLOTS) {
            return -1;
        }
        return PLAYER_TO_GUI[playerSlot];
    }

    public static boolean isMappedGuiSlot(int guiSlot) {
        return guiSlot >= 0 && guiSlot < MAPPED_SLOTS;
    }

    public static ItemStack[] capture(Player player) {
        ItemStack[] contents = new ItemStack[MAPPED_SLOTS];
        PlayerInventory inventory = player.getInventory();
        for (int playerSlot = 0; playerSlot < MAPPED_SLOTS; playerSlot++) {
            ItemStack item = inventory.getItem(playerSlot);
            contents[playerSlot] = item == null || item.getType().isAir() ? null : item.clone();
        }
        return contents;
    }

    public static void clear(Player player) {
        apply(player, new ItemStack[MAPPED_SLOTS]);
    }

    public static void apply(Player player, ItemStack[] contents) {
        if (contents == null) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack[] storage = new ItemStack[STORAGE_SLOTS];
        ItemStack[] armor = new ItemStack[4];
        ItemStack offhand = null;

        for (int playerSlot = 0; playerSlot < MAPPED_SLOTS; playerSlot++) {
            ItemStack item = playerSlot < contents.length ? contents[playerSlot] : null;
            item = item == null || item.getType().isAir() ? null : item.clone();

            if (playerSlot < STORAGE_SLOTS) {
                storage[playerSlot] = item;
            } else if (playerSlot < MAPPED_SLOTS - 1) {
                armor[playerSlot - STORAGE_SLOTS] = item;
            } else {
                offhand = item;
            }
        }

        inventory.setStorageContents(storage);
        inventory.setArmorContents(armor);
        inventory.setItemInOffHand(offhand);
        player.updateInventory();
    }

    public static void copyToGui(ItemStack[] inventory, org.bukkit.inventory.Inventory gui) {
        for (int playerSlot = 0; playerSlot < MAPPED_SLOTS; playerSlot++) {
            int guiSlot = playerToGui(playerSlot);
            if (guiSlot < 0) {
                continue;
            }
            ItemStack item = inventory[playerSlot];
            gui.setItem(guiSlot, item == null ? null : item.clone());
        }
    }

    public static void copyFromGui(org.bukkit.inventory.Inventory gui, Player player) {
        ItemStack[] contents = new ItemStack[MAPPED_SLOTS];
        for (int playerSlot = 0; playerSlot < MAPPED_SLOTS; playerSlot++) {
            int guiSlot = playerToGui(playerSlot);
            if (guiSlot < 0) {
                contents[playerSlot] = null;
                continue;
            }
            ItemStack item = gui.getItem(guiSlot);
            contents[playerSlot] = item == null || item.getType().isAir() ? null : item.clone();
        }
        apply(player, contents);
    }

    private static int[] buildGuiToPlayer() {
        int[] map = new int[MAPPED_SLOTS];
        for (int guiSlot = 0; guiSlot < MAPPED_SLOTS; guiSlot++) {
            map[guiSlot] = -1;
        }
        for (int playerSlot = 0; playerSlot < MAPPED_SLOTS; playerSlot++) {
            int guiSlot = playerToGui(playerSlot);
            if (guiSlot >= 0) {
                map[guiSlot] = playerSlot;
            }
        }
        return map;
    }

    private static int[] buildPlayerToGui() {
        int[] map = new int[MAPPED_SLOTS];
        for (int playerSlot = 0; playerSlot < MAPPED_SLOTS; playerSlot++) {
            map[playerSlot] = -1;
        }
        for (int playerSlot = 9; playerSlot <= 35; playerSlot++) {
            map[playerSlot] = playerSlot - 9;
        }
        for (int playerSlot = 0; playerSlot <= 8; playerSlot++) {
            map[playerSlot] = 27 + playerSlot;
        }
        map[36] = 36;
        map[37] = 37;
        map[38] = 38;
        map[39] = 39;
        map[40] = 40;
        return map;
    }
}
