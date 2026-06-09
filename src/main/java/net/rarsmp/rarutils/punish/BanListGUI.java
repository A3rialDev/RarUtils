package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * 54-slot GUI listing all currently active bans.
 * Reuses the layout helpers from {@link BanHistoryGUI}.
 */
public class BanListGUI {

    public static final int ENTRIES_PER_PAGE = BanHistoryGUI.ENTRIES_PER_PAGE;

    public static void open(Player player, RarUtils plugin, BanListHolder state) {
        List<Punishment> entries = plugin.getPunishmentManager().query(PunishType.BAN, true, null);

        int totalPages = Math.max(1, (int) Math.ceil((double) entries.size() / ENTRIES_PER_PAGE));
        if (state.page >= totalPages) state.page = totalPages - 1;

        // Add page info to title
        String titleText = "&7Ban List - Page " + (state.page + 1) + "/" + totalPages;
        Component title = plugin.getPunishMessageService().getComponent("gui.ban-list-title", 
                "page", (state.page + 1) + "/" + totalPages);
        if (title == null) {
            title = net.kyori.adventure.text.Component.text(titleText);
        }
        
        Inventory inv = Bukkit.createInventory(state, 54, title);

        if (entries.isEmpty()) {
            inv.setItem(49, BanHistoryGUI.makeItem(Material.BARRIER,
                    "&cNo Active Bans", "&7There are currently no active bans."));
        } else {
            int start = state.page * ENTRIES_PER_PAGE;
            for (int i = 0; i < ENTRIES_PER_PAGE && (start + i) < entries.size(); i++) {
                inv.setItem(BanHistoryGUI.CONTENT_SLOTS[i],
                        BanHistoryGUI.buildEntry(entries.get(start + i)));
            }
        }

        // Navigation at bottom corners
        inv.setItem(45, BanHistoryGUI.makeItem(Material.ARROW,
                state.page > 0 ? "&fPrevious" : "&8Previous",
                state.page > 0 ? "&7Go to previous page" : "&8Already on first page"));
        
        inv.setItem(49, BanHistoryGUI.makeItem(Material.EMERALD, "&#E22F2F&lRefresh",
                "&7Refresh ban list",
                "",
                "&8&lBANLIST"));
        
        inv.setItem(53, BanHistoryGUI.makeItem(Material.ARROW,
                state.page + 1 < totalPages ? "&fNext" : "&8Next",
                state.page + 1 < totalPages ? "&7Go to next page" : "&8Already on last page"));

        player.openInventory(inv);
    }
}
