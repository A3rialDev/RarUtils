package net.rarsmp.rarutils.duel;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

public record DuelReplayFrame(
        int tick,
        UUID playerOne,
        UUID playerTwo,
        double p1x, double p1y, double p1z, float p1yaw, float p1pitch,
        double p2x, double p2y, double p2z, float p2yaw, float p2pitch,
        double p1Health, double p2Health,
        List<String> p1Equipment,
        List<String> p2Equipment,
        String event
) {
    public static DuelReplayFrame capture(int tick, org.bukkit.entity.Player one, org.bukkit.entity.Player two, String event) {
        Location a = one.getLocation();
        Location b = two.getLocation();
        return new DuelReplayFrame(
                tick,
                one.getUniqueId(),
                two.getUniqueId(),
                a.getX(), a.getY(), a.getZ(), a.getYaw(), a.getPitch(),
                b.getX(), b.getY(), b.getZ(), b.getYaw(), b.getPitch(),
                one.getHealth(),
                two.getHealth(),
                serializeEquipment(one),
                serializeEquipment(two),
                event == null ? "" : event
        );
    }

    private static List<String> serializeEquipment(org.bukkit.entity.Player player) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        return List.of(
                itemKey(main),
                itemKey(armor.length > 3 ? armor[3] : null),
                itemKey(armor.length > 2 ? armor[2] : null),
                itemKey(armor.length > 1 ? armor[1] : null),
                itemKey(armor.length > 0 ? armor[0] : null),
                itemKey(off)
        );
    }

    private static String itemKey(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return "AIR";
        }
        return stack.getType().name();
    }
}
