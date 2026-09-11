package net.rarsmp.rarutils.kits;

import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fixed 54-slot kit preview layout (matches in-game Kits Preview GUI). */
final class KitPreviewLayout {

    static final int SIZE = 54;
    static final int BACK_SLOT = 45;
    static final int ELYTRA_SLOT = 35;
    static final int BOOTS_SLOT = 36;
    static final int LEGGINGS_SLOT = 37;
    static final int CHESTPLATE_SLOT = 38;
    static final int HELMET_SLOT = 39;
    static final int EXTRA_SLOT = 40;

    private static final int[] CONTENT_SLOTS = {
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 10, 11, 12, 13, 14, 15, 16, 17,
            18, 19, 20, 21, 22, 23, 24, 25, 26,
            27, 28, 29, 30, 31, 32, 33, 34
    };

    private KitPreviewLayout() {
    }

    static Map<Integer, ItemStack> mapItems(Kit kit) {
        if (usesStoredLayout(kit)) {
            return mapStoredLayout(kit);
        }
        return mapAutoLayout(kit);
    }

    private static boolean usesStoredLayout(Kit kit) {
        return kit.getItems().keySet().stream().anyMatch(slot -> slot >= 9);
    }

    private static Map<Integer, ItemStack> mapStoredLayout(Kit kit) {
        Map<Integer, ItemStack> placed = new HashMap<>();
        for (Map.Entry<Integer, ItemStack> entry : kit.getItems().entrySet()) {
            int slot = entry.getKey();
            ItemStack item = entry.getValue();
            if (slot == BACK_SLOT || item == null || item.getType().isAir()) {
                continue;
            }
            if (slot >= 0 && slot < SIZE) {
                placed.put(slot, item.clone());
            }
        }
        return placed;
    }

    private static Map<Integer, ItemStack> mapAutoLayout(Kit kit) {
        List<ItemStack> pool = new ArrayList<>();
        for (ItemStack item : kit.getItems().values()) {
            if (item != null && !item.getType().isAir()) {
                pool.add(item.clone());
            }
        }

        Map<Integer, ItemStack> placed = new HashMap<>();
        putIfPresent(placed, HELMET_SLOT, takeArmor(pool, EquipmentSlot.HEAD));
        putIfPresent(placed, CHESTPLATE_SLOT, takeArmor(pool, EquipmentSlot.CHEST));
        putIfPresent(placed, LEGGINGS_SLOT, takeArmor(pool, EquipmentSlot.LEGS));
        putIfPresent(placed, BOOTS_SLOT, takeArmor(pool, EquipmentSlot.FEET));
        putIfPresent(placed, ELYTRA_SLOT, takeSpecial(pool, Material.ELYTRA));
        putIfPresent(placed, EXTRA_SLOT, takeOffhand(pool));

        int contentIndex = 0;
        for (ItemStack item : pool) {
            if (contentIndex >= CONTENT_SLOTS.length) {
                break;
            }
            placed.put(CONTENT_SLOTS[contentIndex++], item);
        }

        return placed;
    }

    private static void putIfPresent(Map<Integer, ItemStack> placed, int slot, ItemStack item) {
        if (item != null && !item.getType().isAir()) {
            placed.put(slot, item);
        }
    }

    private static ItemStack takeArmor(List<ItemStack> pool, EquipmentSlot slot) {
        for (int i = 0; i < pool.size(); i++) {
            ItemStack item = pool.get(i);
            if (item.getType() == Material.ELYTRA && slot == EquipmentSlot.CHEST) {
                continue;
            }
            EquipmentSlot equipmentSlot = item.getType().getEquipmentSlot();
            if (equipmentSlot == slot) {
                return pool.remove(i);
            }
        }
        return null;
    }

    private static ItemStack takeSpecial(List<ItemStack> pool, Material material) {
        for (int i = 0; i < pool.size(); i++) {
            if (pool.get(i).getType() == material) {
                return pool.remove(i);
            }
        }
        return null;
    }

    private static ItemStack takeOffhand(List<ItemStack> pool) {
        for (int i = 0; i < pool.size(); i++) {
            Material type = pool.get(i).getType();
            if (type == Material.TOTEM_OF_UNDYING || type == Material.SHIELD) {
                return pool.remove(i);
            }
        }
        return null;
    }
}
