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

public class PunishListGUI {

    public static final int ENTRIES_PER_PAGE = 45;

    public static final int SLOT_PREV    = 45;
    public static final int SLOT_PAGE    = 49;
    public static final int SLOT_NEXT    = 53;
    public static final int SLOT_SEARCH  = 47;
    public static final int SLOT_REFRESH = 48;

    public static final int SLOT_SORT = 50;

    public static final int SLOT_ACTIVE_TOGGLE = 51;

    private PunishListGUI() {}

    public static void open(Player viewer, RarUtils plugin, PunishListHolder state) {
        List<Punishment> entries = plugin.getPunishmentManager()
                .query(state.filterType, state.activeOnly, state.search);

        int totalPages = Math.max(1, (int) Math.ceil(entries.size() / (double) ENTRIES_PER_PAGE));
        if (state.page >= totalPages) state.page = totalPages - 1;
        if (state.page < 0) state.page = 0;

        Component title = ChatUtils.colorize("&8PUNISH &7" + (state.page + 1) + "/" + totalPages + " &8- &7"
                + entries.size() + " record" + (entries.size() == 1 ? "" : "s"));
        Inventory inv = Bukkit.createInventory(state, 54, title);
        state.setInventory(inv);

        int start = state.page * ENTRIES_PER_PAGE;
        int end   = Math.min(start + ENTRIES_PER_PAGE, entries.size());
        for (int i = start; i < end; i++) {
            inv.setItem(i - start, buildEntry(entries.get(i)));
        }

        inv.setItem(46, sep(Material.BLACK_STAINED_GLASS_PANE));
        inv.setItem(52, sep(Material.BLACK_STAINED_GLASS_PANE));
        inv.setItem(SLOT_PREV, buildArrow(false, state.page > 0));
        inv.setItem(SLOT_NEXT, buildArrow(true,  state.page < totalPages - 1));
        inv.setItem(SLOT_PAGE, buildPageInfo(state.page + 1, totalPages, entries.size()));
        inv.setItem(SLOT_REFRESH, buildRefresh());
        inv.setItem(SLOT_SORT, buildSort(state.filterType));
        inv.setItem(SLOT_ACTIVE_TOGGLE, buildActiveToggle(state.activeOnly));
        inv.setItem(SLOT_SEARCH, buildSearch(state.search));

        viewer.openInventory(inv);
    }

    private static ItemStack buildEntry(Punishment p) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta  = (SkullMeta) skull.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(p.getPlayerUuid()));

        String status = p.isActive() && !p.isExpired() ? "§aActive" : "§8Expired";

        meta.displayName(ChatUtils.colorizeGuiItemName(
                "&f" + p.getPlayerName() + " &8| " + p.getType().getColor() + p.getType().getIcon() + " " + p.getType().getDisplay()));

        List<String> lore = new ArrayList<>();
        lore.add("§8┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄");
        lore.add("§8▸ §7Ticket ID: §b" + p.getId());
        lore.add("§8▸ §7Type:      " + p.getType().label());
        lore.add("§8▸ §7Status:    " + status);
        lore.add("§8▸ §7Reason:    §f" + p.getReason());
        lore.add("§8▸ §7Staff:     §7" + p.getStaffName());
        lore.add("§8▸ §7Issued:    §f" + p.getFormattedIssuedAt());
        lore.add("§8▸ §7Expires:   " + p.getFormattedExpiresAt());
        lore.add("§8▸ §7Remaining: " + p.getFormattedRemaining());
        if (!p.getNotes().isEmpty()) {
            lore.add("§8▸ §7Notes:    §e" + p.getNotes().size() + " note(s)");
        }
        lore.add("§8┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄");
        lore.add("§7Left-click  §8» §fQuick info");
        lore.add("§7Right-click §8» §cQuick Revoke");

        meta.lore(ChatUtils.colorizeList(lore));
        skull.setItemMeta(meta);
        return skull;
    }

    private static ItemStack buildSearch(String current) {
        ItemStack item = new ItemStack(Material.COMPASS);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&7Search"));
        List<String> lore = new ArrayList<>();
        lore.add("§8▸ §7Current: §f" + (current != null ? current : "§8None"));
        lore.add("");
        lore.add("§7Click to type in chat.");
        if (current != null) lore.add("§7Right-click to §cclear§7.");
        meta.lore(ChatUtils.colorizeList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildRefresh() {
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&7Refresh"));
        meta.lore(ChatUtils.colorizeList(List.of("§7Reload data from storage.")));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildSort(PunishType current) {
        PunishType next = nextFilter(current);
        Material mat;
        String name;
        String activeLabel;
        String nextLabel;
        if (current == null) {
            mat = Material.HOPPER;
            name = "&7Sorter: &fAll Types";
            activeLabel = "All Types";
        } else {
            mat = current.getBadge();
            name = "&7Sorter: " + current.getColor() + current.getIcon() + " " + current.getDisplay();
            activeLabel = current.getDisplay();
        }
        if (next == null) {
            nextLabel = "All Types";
        } else {
            nextLabel = next.getDisplay();
        }
        ItemStack item = new ItemStack(mat);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(name));
        List<String> lore = new ArrayList<>();
        lore.add("§8▸ §7Current: §f" + activeLabel);
        lore.add("§8▸ §7Next: §f" + nextLabel);
        lore.add("");
        lore.add("§7Click to cycle sorting type.");
        meta.lore(ChatUtils.colorizeList(lore));
        item.setItemMeta(meta);
        return item;
    }

    public static PunishType nextFilter(PunishType current) {
        if (current == null) return PunishType.BAN;
        return switch (current) {
            case BAN -> PunishType.MUTE;
            case MUTE -> PunishType.WARN;
            case WARN -> PunishType.KICK;
            case KICK, BLACKLIST -> null;
        };
    }

    private static ItemStack buildActiveToggle(boolean activeOnly) {
        Material mat  = activeOnly ? Material.LIME_DYE : Material.GRAY_DYE;
        String   name = activeOnly ? "&7Status: &aActive" : "&7Status: &fAll";
        ItemStack item = new ItemStack(mat);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(name));
        meta.lore(ChatUtils.colorizeList(List.of("§7Toggle to show all / active-only.")));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildArrow(boolean forward, boolean enabled) {
        Material mat  = enabled ? Material.ARROW : Material.BARRIER;
        String   name = forward
                ? (enabled ? "&aNext Page &8»" : "&8Next Page")
                : (enabled ? "&8« &aPrevious Page" : "&8Previous Page");
        ItemStack item = new ItemStack(mat);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(name));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildPageInfo(int page, int total, int count) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta  meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&7Page &f" + page + "&8/&f" + total));
        meta.lore(ChatUtils.colorizeList(List.of(
                "§7Total records: §f" + count
        )));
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
