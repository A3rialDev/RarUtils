package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

public class PunishDetailGUI {

    public static final int SLOT_SKULL = 10;
    public static final int SLOT_INFO = 12;
    public static final int SLOT_BADGE = 14;
    public static final int SLOT_STATUS = 16;
    public static final int SLOT_STAFF = 19;
    public static final int SLOT_REASON = 22;
    public static final int SLOT_NOTES = 25;
    public static final int SLOT_EXT_1H = 28;
    public static final int SLOT_EXT_1D = 29;
    public static final int SLOT_EXT_7D = 30;
    public static final int SLOT_EXT_30D = 31;
    public static final int SLOT_PERM = 33;
    public static final int SLOT_REVOKE = 37;
    public static final int SLOT_BACK = 40;
    public static final int SLOT_HISTORY_BACK = 22;

    private PunishDetailGUI() {}

    public static void open(Player viewer, Punishment p, PunishListHolder listState, RarUtils plugin) {
        openInternal(viewer, p, new PunishDetailHolder(p, listState), plugin, false);
    }

    public static void openFromHistory(Player viewer, Punishment p, BanHistoryHolder historyState, RarUtils plugin) {
        PunishDetailHolder holder = new PunishDetailHolder(p, historyState);
        openInternal(viewer, p, holder, plugin, true);
    }

    public static void openLookup(Player viewer, Punishment p, RarUtils plugin) {
        openInternal(viewer, p, new PunishDetailHolder(p), plugin, false);
    }

    private static void openInternal(Player viewer, Punishment p, PunishDetailHolder holder,
                                     RarUtils plugin, boolean compact) {
        Component title = TextUtil.parseGuiTitle(compact
                ? p.getPlayerName() + " &8| &f" + p.getType().getDisplay()
                : p.getPlayerName() + " &8| &f" + p.getId());
        int size = compact ? 27 : 54;
        Inventory inv = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inv);
        PunishGuiUtil.applyOutline(inv);

        if (compact) {
            inv.setItem(11, buildSkull(p));
            inv.setItem(13, buildInfoCompact(p));
            inv.setItem(15, buildStatusCompact(p));
            inv.setItem(SLOT_HISTORY_BACK, buildBackCompact(plugin));
            viewer.openInventory(inv);
            return;
        }

        inv.setItem(SLOT_SKULL, buildSkull(p));
        inv.setItem(SLOT_INFO, buildInfo(p));
        inv.setItem(SLOT_BADGE, buildBadge(p));
        inv.setItem(SLOT_STATUS, buildStatus(p));
        inv.setItem(SLOT_STAFF, buildStaffInfo(p));
        inv.setItem(SLOT_REASON, buildReason(p));
        inv.setItem(SLOT_NOTES, buildNotesBtn(p));

        boolean canModify = p.isActive() && !p.isExpired();
        if (canModify) {
            inv.setItem(SLOT_EXT_1H, buildExtend("+1 Hour", Material.LIME_DYE));
            inv.setItem(SLOT_EXT_1D, buildExtend("+1 Day", Material.LIME_DYE));
            inv.setItem(SLOT_EXT_7D, buildExtend("+7 Days", Material.GREEN_DYE));
            inv.setItem(SLOT_EXT_30D, buildExtend("+30 Days", Material.GREEN_DYE));
            if (!p.isPermanent()) {
                inv.setItem(SLOT_PERM, buildMakePerm());
            }
        }

        if (p.isActive()) {
            inv.setItem(SLOT_REVOKE, buildRevoke());
        }

        inv.setItem(SLOT_BACK, buildBack(plugin));
        viewer.openInventory(inv);
    }

    private static ItemStack buildSkull(Punishment p) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(p.getPlayerUuid()));
        meta.displayName(TextUtil.parseGuiItemName("&#F29348&l" + p.getPlayerName()));
        meta.lore(TextUtil.parseGuiLoreList(List.of(
                "&8Player",
                "&7",
                "&#F29348Information:",
                "&fType: " + p.getType().getColor() + p.getType().getDisplay(),
                "&fID: &#F29348" + p.getId()
        )));
        skull.setItemMeta(meta);
        return skull;
    }

    private static ItemStack buildInfo(Punishment p) {
        return labeledItem(Material.PAPER, "&#F29348&lDetails", List.of(
                "&8Punishment",
                "&7",
                "&#F29348Information:",
                "&fIdentifier: &#F29348" + p.getId(),
                "&fIssued: &7" + p.getFormattedIssuedAt(),
                "&fExpires: &7" + p.getFormattedExpiresAt(),
                "&fRemaining: &7" + p.getFormattedRemaining()
        ));
    }

    private static ItemStack buildBadge(Punishment p) {
        ItemStack item = new ItemStack(p.getType().getBadge());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.parseGuiItemName(p.getType().getColor() + "&l" + p.getType().getDisplay()));
        meta.lore(TextUtil.parseGuiLoreList(List.of(
                "&8Type",
                "&7",
                "&#F29348Information:",
                "&f" + p.getType().getDisplay() + " punishment"
        )));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildStatus(Punishment p) {
        boolean active = p.isActive() && !p.isExpired();
        Material mat = active ? Material.LIME_DYE : Material.GRAY_DYE;
        String name = active ? "&#55FF55&lActive" : "&#888888&lInactive";
        return labeledItem(mat, name, List.of(
                "&8Status",
                "&7",
                "&#F29348Information:",
                active ? "&fThis punishment is currently active." : "&fThis punishment is no longer active."
        ));
    }

    private static ItemStack buildInfoCompact(Punishment p) {
        return labeledItem(Material.PAPER, "&#F29348&lDetails", List.of(
                "&8Punishment",
                "&7",
                "&#F29348Information:",
                "&fReason: &7" + p.getReason(),
                "&fStaff: &7" + p.getStaffName(),
                "&fID: &#F29348" + p.getId()
        ));
    }

    private static ItemStack buildStatusCompact(Punishment p) {
        boolean active = p.isActive() && !p.isExpired();
        return labeledItem(active ? Material.LIME_DYE : Material.GRAY_DYE,
                active ? "&#55FF55&lActive" : "&#888888&lInactive",
                List.of(
                        "&8Status",
                        "&7",
                        "&#F29348Information:",
                        "&fIssued: &7" + p.getFormattedIssuedAt(),
                        "&fExpires: &7" + p.getFormattedExpiresAt()
                ));
    }

    private static ItemStack buildStaffInfo(Punishment p) {
        return labeledItem(Material.SHIELD, "&#F29348&lStaff", List.of(
                "&8Staff",
                "&7",
                "&#F29348Information:",
                "&fName: &7" + p.getStaffName(),
                "&fUUID: &8" + p.getStaffUuid()
        ));
    }

    private static ItemStack buildReason(Punishment p) {
        return labeledItem(Material.WRITABLE_BOOK, "&#F29348&lReason", List.of(
                "&8Reason",
                "&7",
                "&#F29348Information:",
                "&f" + p.getReason()
        ));
    }

    private static ItemStack buildNotesBtn(Punishment p) {
        int count = p.getNotes().size();
        List<String> lore = new ArrayList<>();
        lore.add("&8Notes");
        lore.add("&7");
        lore.add("&#F29348Information:");
        if (count == 0) {
            lore.add("&fNo notes yet.");
        } else {
            int show = Math.min(count, 4);
            for (int i = count - 1; i >= count - show; i--) {
                lore.add("&7- " + p.getNotes().get(i));
            }
            if (count > 4) {
                lore.add("&7...and " + (count - 4) + " more.");
            }
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to add a note"));
        return labeledItem(Material.FEATHER, "&#F29348&lNotes &8(" + count + ")", lore);
    }

    private static ItemStack buildExtend(String label, Material mat) {
        return labeledItem(mat, "&#55FF55&l" + label, List.of(
                "&8Extend",
                "&7",
                "&#55FF55Information:",
                "&fAdds " + label.replace("+", "") + " to this punishment.",
                "&7",
                TextUtil.guiClickLine("to extend")
        ));
    }

    private static ItemStack buildMakePerm() {
        return labeledItem(Material.NETHER_STAR, "&#FF5555&lMake Permanent", List.of(
                "&8Permanent",
                "&7",
                "&#FF5555Information:",
                "&fRemoves the expiry date.",
                "&fUse revoke instead to undo.",
                "&7",
                TextUtil.guiClickLine("to make permanent")
        ));
    }

    private static ItemStack buildRevoke() {
        return labeledItem(Material.TNT, "&#FF5555&lRevoke", List.of(
                "&8Revoke",
                "&7",
                "&#FF5555Information:",
                "&fImmediately deactivates this punishment.",
                "&7",
                "&#FF5555▶ &#FF5555&l&nRIGHT-CLICK&r &#FF5555to confirm"
        ));
    }

    private static ItemStack buildBack(RarUtils plugin) {
        return GuiCloseItems.build(plugin);
    }

    private static ItemStack buildBackCompact(RarUtils plugin) {
        ItemStack item = GuiCloseItems.build(plugin);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName("&#FF5555&lBack"));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Back",
                    "&7",
                    "&#FF5555Information:",
                    "&fReturn to the history list.",
                    "&7",
                    TextUtil.guiClickLine("to go back")
            )));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack labeledItem(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(TextUtil.parseGuiItemName(name));
        meta.lore(TextUtil.parseGuiLoreList(lore));
        item.setItemMeta(meta);
        return item;
    }
}
