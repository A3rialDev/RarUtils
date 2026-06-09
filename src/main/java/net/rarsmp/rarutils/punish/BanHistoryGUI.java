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
import java.util.stream.Collectors;

/**
 * 27-slot history GUI for a single player's bans or mutes.
 *
 * Layout:
 *   Row 0 (0-8)  : top border
 *   Row 1        : 7 content slots (10-16 pattern adapted to 27 layout)
 *   Row 2 (18-26): prev(18) / return(22) / next(26)
 */
public class BanHistoryGUI {

    public static final int ENTRIES_PER_PAGE = 45; // 54 slots - 9 navigation slots

    // Fill slots 0-44 (all except bottom row)
    public static final int[] CONTENT_SLOTS;
    static {
        CONTENT_SLOTS = new int[ENTRIES_PER_PAGE];
        for (int i = 0; i < ENTRIES_PER_PAGE; i++) {
            CONTENT_SLOTS[i] = i;
        }
    }

    public static final int SLOT_PREV  = 18;
    public static final int SLOT_CLOSE = 22;
    public static final int SLOT_NEXT  = 26;

    // ---- Open ----

    public static void open(Player player, RarUtils plugin, BanHistoryHolder state) {
        List<Punishment> entries = plugin.getPunishmentManager()
                .getForPlayer(state.playerUuid)
                .stream()
                .filter(p -> p.getType() == state.type)
                .collect(Collectors.toList());

        int totalPages = Math.max(1, (int) Math.ceil((double) entries.size() / ENTRIES_PER_PAGE));
        if (state.page >= totalPages) state.page = totalPages - 1;

        // Add page info to title
        String typeName = state.type == PunishType.BAN ? "Ban History" : "Mute History";
        String titleText = "&7" + typeName + " - Page " + (state.page + 1) + "/" + totalPages;
        
        String titleKey = state.type == PunishType.BAN
                ? "gui.ban-history-title"
                : "gui.mute-history-title";
        Component title = plugin.getPunishMessageService()
                .getComponent(titleKey, "player", state.playerName, "page", (state.page + 1) + "/" + totalPages);
        if (title == null) {
            title = net.kyori.adventure.text.Component.text(titleText);
        }

        Inventory inv = Bukkit.createInventory(state, 54, title);

        if (entries.isEmpty()) {
            String typeLower = state.type == PunishType.BAN ? "ban" : "mute";
            inv.setItem(49, makeItem(Material.BARRIER, "&cNo History",
                    "&7This player has no " + typeLower + " history."));
        } else {
            int start = state.page * ENTRIES_PER_PAGE;
            for (int i = 0; i < ENTRIES_PER_PAGE && (start + i) < entries.size(); i++) {
                inv.setItem(CONTENT_SLOTS[i], buildEntry(entries.get(start + i)));
            }
        }

        // Navigation at bottom corners
        String historyType = state.type == PunishType.BAN ? "BANHISTORY" : "MUTEHISTORY";
        
        inv.setItem(45, makeItem(Material.ARROW,
                state.page > 0 ? "&fPrevious" : "&8Previous",
                state.page > 0 ? "&7Go to previous page" : "&8Already on first page"));
        
        inv.setItem(49, makeItem(Material.EMERALD, "&#E22F2F&lRefresh",
                "&7Refresh " + historyType.toLowerCase() + " list",
                "",
                "&8&l" + historyType));
        
        inv.setItem(53, makeItem(Material.ARROW,
                state.page + 1 < totalPages ? "&fNext" : "&8Next",
                state.page + 1 < totalPages ? "&7Go to next page" : "&8Already on last page"));

        player.openInventory(inv);
    }

    // ---- Entry item ----

    public static ItemStack buildEntry(Punishment p) {
        Material mat = entryMaterial(p);

        String status  = (p.isActive() && !p.isExpired()) ? "&aActive" : "&8Inactive";
        String expires;
        if (p.isPermanent()) {
            expires = "&cPermanent";
        } else if (p.isExpired()) {
            expires = "&8Expired";
        } else {
            expires = "&f" + Punishment.formatDuration(p.getRemainingMs());
        }

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(p.getPlayerUuid()));
        meta.displayName(ChatUtils.colorizeGuiItemName(
                p.getType().getColor() + "&l" + p.getType().name() + " &8| &f" + p.getPlayerName()));
        meta.lore(ChatUtils.colorizeList(List.of(
                "&7Reason:  &f" + p.getReason(),
                "&7Staff:   &f" + p.getStaffName(),
                "&7Date:    &f" + p.getFormattedIssuedAt(),
                "&7Expires: " + expires,
                "&7ID:      &b" + p.getId(),
                "",
                "&7Status:  " + status,
                "",
                "&7Left-click to view details"
        )));
        head.setItemMeta(meta);
        return head;
    }

    private static ItemStack makeEntryFallback(Punishment p, Material mat, String status, String expires) {
        return makeItem(mat,
                p.getType().getColor() + "&l" + p.getType().name() + " &8| &f" + p.getPlayerName(),
                "&7Reason:  &f" + p.getReason(),
                "&7Staff:   &f" + p.getStaffName(),
                "&7Date:    &f" + p.getFormattedIssuedAt(),
                "&7Expires: " + expires,
                "&7ID:      &b" + p.getId(),
                "",
                "&7Status:  " + status,
                "",
                "&7Left-click to view details");
    }

    private static Material entryMaterial(Punishment p) {
        if (!p.isActive() || p.isExpired()) return Material.GRAY_WOOL;
        return switch (p.getType()) {
            case BAN       -> Material.RED_WOOL;
            case MUTE      -> Material.ORANGE_WOOL;
            case KICK      -> Material.YELLOW_WOOL;
            case WARN      -> Material.LIME_WOOL;
            case BLACKLIST -> Material.BLACK_WOOL;
        };
    }

    // ---- Helpers ----

    public static ItemStack makeItem(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta  = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(name));
        if (lore.length > 0) {
            List<Component> comps = new ArrayList<>();
            for (String line : lore) comps.add(ChatUtils.colorize(line));
            meta.lore(comps);
        }
        item.setItemMeta(meta);
        return item;
    }

    private static void fillBorder(Inventory inv, ItemStack glass) {
        for (int i = 0; i < 9; i++) inv.setItem(i, glass);
        for (int i = 18; i < 27; i++) inv.setItem(i, glass);
        inv.setItem(9, glass);
        inv.setItem(17, glass);
    }

    private static void placeNavigation(Inventory inv, int page, int totalPages) {
        inv.setItem(SLOT_PREV, makeItem(Material.ARROW,
                page > 0 ? "&f◀ Back Page" : "&8◀ Back Page",
                page > 0 ? "&7Go to page &f" + page : "&8Already on first page"));

        inv.setItem(SLOT_CLOSE, makeItem(Material.SKULL_BANNER_PATTERN, "&#FF0000&lClose",
                "&7Back to previous menu"));

        inv.setItem(SLOT_NEXT, makeItem(Material.ARROW,
                page + 1 < totalPages ? "&fNext Page ▶" : "&8Next Page ▶",
                page + 1 < totalPages ? "&7Go to page &f" + (page + 2) : "&8Already on last page"));
    }
}
