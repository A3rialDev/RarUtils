package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class WaveConfirmGUI {

    public static final int SLOT_CONFIRM = 11;
    public static final int SLOT_INFO = 13;
    public static final int SLOT_CANCEL = 15;

    public static void open(Player player, RarUtils plugin, WaveConfirmHolder.WaveType type) {
        boolean isUnban = type == WaveConfirmHolder.WaveType.UNBAN;

        String titleKey = isUnban ? "gui.wave-confirm-unban-title" : "gui.wave-confirm-unmute-title";
        String configured = plugin.getPunishMessageService().get(titleKey);
        Component title = TextUtil.parseGuiTitle(configured.isBlank()
                ? (isUnban ? "Confirm Unban Wave" : "Confirm Unmute Wave")
                : configured);

        Inventory inv = Bukkit.createInventory(new WaveConfirmHolder(type), 27, title);
        PunishGuiUtil.applyOutline(inv);

        String accent = isUnban ? "&#FF5555" : "&#FFAA00";
        String action = isUnban ? "unban all active players" : "unmute all active players";
        inv.setItem(SLOT_INFO, BanHistoryGUI.makeItem(Material.PAPER,
                accent + "&lConfirm Wave",
                "&8Wave",
                "&7",
                accent + "Information:",
                "&fThis will revoke every active " + (isUnban ? "ban" : "mute") + ".",
                "&fThis action cannot be undone.",
                "&7",
                "&fStaff only."));

        inv.setItem(SLOT_CONFIRM, BanHistoryGUI.makeItem(Material.LIME_STAINED_GLASS_PANE,
                TextUtil.GUI_CONFIRM_COLOR + "&lConfirm",
                "&8Confirm",
                "&7",
                TextUtil.guiConfirmInformationHeader(),
                "&fProceed with the wave.",
                "&7",
                TextUtil.guiConfirmClickLine("to " + action)));

        inv.setItem(SLOT_CANCEL, BanHistoryGUI.makeItem(Material.RED_STAINED_GLASS_PANE,
                "&#FF5555&lCancel",
                "&8Cancel",
                "&7",
                "&#FF5555Information:",
                "&fAbort this action.",
                "&7",
                TextUtil.guiClickLine("to cancel")));

        player.openInventory(inv);
    }
}
