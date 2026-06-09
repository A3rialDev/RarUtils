package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ChatUtils;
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

    public static final int SLOT_SKULL     = 2;
    public static final int SLOT_INFO      = 4;
    public static final int SLOT_BADGE     = 7;
    public static final int SLOT_STATUS    = 8;
    public static final int SLOT_STAFF     = 10;
    public static final int SLOT_REASON    = 13;
    public static final int SLOT_NOTES     = 17;
    public static final int SLOT_EXT_1H    = 19;
    public static final int SLOT_EXT_1D    = 20;
    public static final int SLOT_EXT_7D    = 21;
    public static final int SLOT_EXT_30D   = 22;
    public static final int SLOT_PERM      = 24;
    public static final int SLOT_REVOKE    = 31;
    public static final int SLOT_BACK      = 45;
    public static final int SLOT_HISTORY_BACK = 22;

    private PunishDetailGUI() {}

    public static void open(Player viewer, Punishment p, PunishListHolder listState, RarUtils plugin) {
        PunishDetailHolder holder = new PunishDetailHolder(p, listState);
        openInternal(viewer, p, holder, plugin);
    }

    public static void openFromHistory(Player viewer, Punishment p, BanHistoryHolder historyState, RarUtils plugin) {
        PunishDetailHolder holder = new PunishDetailHolder(p, historyState);
        Component title = ChatUtils.colorize("&8Punishment &8- &f" + p.getPlayerName());
        Inventory inv = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inv);

        ItemStack bg = sep(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < 27; i++) inv.setItem(i, bg);

        inv.setItem(11, buildSkull(p));
        inv.setItem(13, buildInfoCompact(p));
        inv.setItem(15, buildStatusCompact(p));
        inv.setItem(SLOT_HISTORY_BACK, buildHistoryBack());

        viewer.openInventory(inv);
    }

    private static void openInternal(Player viewer, Punishment p, PunishDetailHolder holder, RarUtils plugin) {
        Component title = ChatUtils.colorize("&8✦ &f" + p.getPlayerName() + " &8| &b" + p.getId());
        Inventory inv = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inv);

        ItemStack bg = sep(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) inv.setItem(i, bg);

        inv.setItem(SLOT_SKULL,  buildSkull(p));
        inv.setItem(SLOT_INFO,   buildInfo(p));
        inv.setItem(SLOT_BADGE,  buildBadge(p));
        inv.setItem(SLOT_STATUS, buildStatus(p));

        inv.setItem(SLOT_STAFF,  buildStaffInfo(p));
        inv.setItem(SLOT_REASON, buildReason(p));
        inv.setItem(SLOT_NOTES,  buildNotesBtn(p));

        boolean canModify = p.isActive() && !p.isExpired();
        if (canModify) {
            inv.setItem(SLOT_EXT_1H,  buildExtend( 3_600_000L,       "+1 Hour",  Material.LIME_DYE));
            inv.setItem(SLOT_EXT_1D,  buildExtend( 86_400_000L,      "+1 Day",   Material.LIME_DYE));
            inv.setItem(SLOT_EXT_7D,  buildExtend( 604_800_000L,     "+7 Days",  Material.GREEN_DYE));
            inv.setItem(SLOT_EXT_30D, buildExtend(2_592_000_000L,   "+30 Days", Material.GREEN_DYE));
            if (!p.isPermanent()) inv.setItem(SLOT_PERM, buildMakePerm());
        }

        if (p.isActive()) inv.setItem(SLOT_REVOKE, buildRevoke());

        inv.setItem(SLOT_BACK, buildBack());

        viewer.openInventory(inv);
    }

    private static ItemStack buildSkull(Punishment p) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta  = (SkullMeta) skull.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(p.getPlayerUuid()));
        meta.displayName(ChatUtils.colorizeGuiItemName("&f" + p.getPlayerName()));
        meta.lore(ChatUtils.colorizeList(List.of("§7UUID: §8" + p.getPlayerUuid())));
        skull.setItemMeta(meta);
        return skull;
    }

    private static ItemStack buildInfo(Punishment p) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&fPunishment Info"));
        List<String> lore = new ArrayList<>();
        lore.add("§8┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄");
        lore.add("§8▸ §7Ticket ID:  §b" + p.getId());
        lore.add("§8▸ §7Type:       " + p.getType().label());
        lore.add("§8▸ §7Issued:     §f" + p.getFormattedIssuedAt());
        lore.add("§8▸ §7Expires:    " + p.getFormattedExpiresAt());
        lore.add("§8▸ §7Remaining:  " + p.getFormattedRemaining());
        lore.add("§8┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄");
        meta.lore(ChatUtils.colorizeList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildBadge(Punishment p) {
        ItemStack item = new ItemStack(p.getType().getBadge());
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(p.getType().label()));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildStatus(Punishment p) {
        boolean active = p.isActive() && !p.isExpired();
        Material mat   = active ? Material.LIME_CONCRETE : Material.RED_CONCRETE;
        String   name  = active ? "&a&lACTIVE" : "&c&lINACTIVE";
        ItemStack item = new ItemStack(mat);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(name));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildInfoCompact(Punishment p) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&fPunishment Details"));
        meta.lore(ChatUtils.colorizeList(List.of(
                "&7Type: &f" + p.getType().getDisplay(),
                "&7Reason: &f" + p.getReason(),
                "&7Staff: &f" + p.getStaffName(),
                "&7ID: &b" + p.getId()
        )));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildStatusCompact(Punishment p) {
        ItemStack item = new ItemStack(p.isActive() && !p.isExpired() ? Material.LIME_DYE : Material.GRAY_DYE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName((p.isActive() && !p.isExpired() ? "&aActive" : "&8Inactive")));
        meta.lore(ChatUtils.colorizeList(List.of(
                "&7Issued: &f" + p.getFormattedIssuedAt(),
                "&7Expires: &f" + p.getFormattedExpiresAt()
        )));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildStaffInfo(Punishment p) {
        ItemStack item = new ItemStack(Material.SHIELD);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&7Issued By"));
        List<String> lore = new ArrayList<>();
        lore.add("§8▸ §7Name: §f" + p.getStaffName());
        lore.add("§8▸ §7UUID: §8" + p.getStaffUuid());
        meta.lore(ChatUtils.colorizeList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildReason(Punishment p) {
        ItemStack item = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&eReason"));
        meta.lore(ChatUtils.colorizeList(List.of("§f" + p.getReason())));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildNotesBtn(Punishment p) {
        ItemStack item = new ItemStack(Material.FEATHER);
        ItemMeta  meta = item.getItemMeta();
        int count = p.getNotes().size();
        meta.displayName(ChatUtils.colorizeGuiItemName("&eNotes &8(" + count + ")"));
        List<String> lore = new ArrayList<>();
        if (count == 0) {
            lore.add("§8No notes yet.");
        } else {
            int show = Math.min(count, 5);
            for (int i = count - 1; i >= count - show; i--) {
                lore.add("§8▸ §7" + p.getNotes().get(i));
            }
            if (count > 5) lore.add("§8...and §7" + (count - 5) + " §8more.");
        }
        lore.add("");
        lore.add("§7Left-click §8» §fAdd a note (chat)");
        meta.lore(ChatUtils.colorizeList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildExtend(long ms, String label, Material mat) {
        ItemStack item = new ItemStack(mat);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&a" + label));
        meta.lore(ChatUtils.colorizeList(List.of("§7Extends the punishment by §f" + label + "§7.")));
        item.setItemMeta(meta);

        return item;
    }

    private static ItemStack buildMakePerm() {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&c&lMake Permanent"));
        meta.lore(ChatUtils.colorizeList(List.of(
                "§7Removes the expiry date.",
                "§cThis cannot be undone (use Revoke instead).")));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildRevoke() {
        ItemStack item = new ItemStack(Material.TNT);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&c&lRevoke Punishment"));
        meta.lore(ChatUtils.colorizeList(List.of(
                "§7Immediately deactivates this punishment.",
                "§eRight-click to confirm.")));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildBack() {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&7« Back to List"));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildHistoryBack() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&cReturn"));
        meta.lore(ChatUtils.colorizeList(List.of("&7Back to history list")));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack sep(Material mat) {
        ItemStack item = new ItemStack(mat);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(" "));
        item.setItemMeta(meta);
        return item;
    }
}
