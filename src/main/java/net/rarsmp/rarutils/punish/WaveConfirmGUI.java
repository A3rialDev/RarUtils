package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * 27-slot confirmation GUI for unban/unmute waves.
 *
 * Layout:
 *   [G][G][G][G][G][G][G][G][G]
 *   [G][G][OK][G][INFO][G][NO][G][G]
 *   [G][G][G][G][G][G][G][G][G]
 */
public class WaveConfirmGUI {

    public static final int SLOT_CONFIRM = 11;
    public static final int SLOT_INFO    = 13;
    public static final int SLOT_CANCEL  = 15;

    public static void open(Player player, RarUtils plugin, WaveConfirmHolder.WaveType type) {
        boolean isUnban = type == WaveConfirmHolder.WaveType.UNBAN;

        String titleKey = isUnban
                ? "gui.wave-confirm-unban-title"
                : "gui.wave-confirm-unmute-title";
        Component title = plugin.getPunishMessageService().getComponent(titleKey);

        Inventory inv = Bukkit.createInventory(new WaveConfirmHolder(type), 27, title);

        ItemStack glass = BanHistoryGUI.makeItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) inv.setItem(i, glass);

        // Info item
        String infoName = isUnban ? "&e&lConfirm Unban Wave" : "&e&lConfirm Unmute Wave";
        String infoDesc = isUnban
                ? "&7This will revoke every active ban."
                : "&7This will revoke every active mute.";

        inv.setItem(SLOT_INFO, BanHistoryGUI.makeItem(Material.PAPER,
                infoName,
                infoDesc,
                "",
                "&7Green  &8» &aConfirm",
                "&7Red    &8» &cCancel"));

        // Confirm – green shulker
        inv.setItem(SLOT_CONFIRM, BanHistoryGUI.makeItem(Material.GREEN_SHULKER_BOX,
                "&a&lConfirm",
                "&7Proceed with the wave."));

        // Cancel – red shulker
        inv.setItem(SLOT_CANCEL, BanHistoryGUI.makeItem(Material.RED_SHULKER_BOX,
                "&c&lCancel",
                "&7Abort this action."));

        plugin.getPunishMessageService().playSound(player, "gui-open");
        player.openInventory(inv);
    }
}
