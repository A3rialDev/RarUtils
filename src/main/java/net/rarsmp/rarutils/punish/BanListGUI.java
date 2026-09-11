package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class BanListGUI {

    public static final int ENTRIES_PER_PAGE = PunishGuiUtil.ENTRIES_PER_PAGE;

    public static void open(Player player, RarUtils plugin, BanListHolder state) {
        List<Punishment> entries = sortedEntries(plugin, state);

        int totalPages = Math.max(1, (int) Math.ceil((double) entries.size() / ENTRIES_PER_PAGE));
        if (state.page >= totalPages) {
            state.page = totalPages - 1;
        }

        String titleText = plugin.getPunishMessageService().get("gui.ban-list-title",
                "page", (state.page + 1) + "/" + totalPages);
        Component title = TextUtil.parseGuiTitle(titleText.isBlank()
                ? "Active Bans &7(" + (state.page + 1) + "/" + totalPages + ")"
                : titleText);

        Inventory inv = Bukkit.createInventory(state, 54, title);
        PunishGuiUtil.applyOutline(inv);

        if (entries.isEmpty()) {
            inv.setItem(22, BanHistoryGUI.makeItem(Material.BARRIER,
                    "&#E22F2F&lNo Active Bans", "&fThere are currently no active bans."));
        } else {
            int start = state.page * ENTRIES_PER_PAGE;
            for (int i = 0; i < ENTRIES_PER_PAGE && (start + i) < entries.size(); i++) {
                inv.setItem(PunishGuiUtil.CONTENT_SLOTS[i],
                        BanHistoryGUI.buildEntry(plugin, entries.get(start + i)));
            }
        }

        FileConfiguration messages = plugin.getPunishMessageService().config();
        String accent = PunishGuiUtil.accentTag(messages);

        inv.setItem(BanHistoryGUI.SLOT_PREV, PunishGuiUtil.arrow(accent, false, state.page > 0));
        inv.setItem(BanHistoryGUI.SLOT_REFRESH, PunishGuiUtil.refresh(accent));
        inv.setItem(BanHistoryGUI.SLOT_SORT, PunishGuiUtil.historySort(accent, state.sort));
        inv.setItem(BanHistoryGUI.SLOT_SEARCH, PunishGuiUtil.search(accent, "Bans",
                state.search, false));
        inv.setItem(BanHistoryGUI.SLOT_NEXT, PunishGuiUtil.arrow(accent, true, state.page + 1 < totalPages));

        player.openInventory(inv);
    }

    private static List<Punishment> sortedEntries(RarUtils plugin, BanListHolder state) {
        String query = state.search == null ? "" : state.search.trim().toLowerCase(Locale.ROOT);
        List<Punishment> entries = plugin.getPunishmentManager().query(PunishType.BAN, true, null)
                .stream()
                .filter(p -> query.isEmpty()
                        || p.getPlayerName().toLowerCase(Locale.ROOT).contains(query)
                        || p.getId().toLowerCase(Locale.ROOT).contains(query)
                        || p.getReason().toLowerCase(Locale.ROOT).contains(query))
                .collect(Collectors.toList());

        Comparator<Punishment> comparator = switch (state.sort) {
            case OLDEST -> Comparator.comparingLong(Punishment::getIssuedAt);
            case ACTIVE_FIRST -> Comparator
                    .comparing((Punishment p) -> !(p.isActive() && !p.isExpired()))
                    .thenComparing(Comparator.comparingLong(Punishment::getIssuedAt).reversed());
            case NEWEST -> Comparator.comparingLong(Punishment::getIssuedAt).reversed();
        };
        entries.sort(comparator);
        return entries;
    }
}
