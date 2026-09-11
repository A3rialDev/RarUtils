package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class BanHistoryGUI {

    public static final int ENTRIES_PER_PAGE = PunishGuiUtil.ENTRIES_PER_PAGE;
    public static final int[] CONTENT_SLOTS = PunishGuiUtil.CONTENT_SLOTS;
    public static final int SLOT_PREV = PunishGuiUtil.SLOT_PREV;
    public static final int SLOT_SEARCH = PunishGuiUtil.SLOT_SEARCH;
    public static final int SLOT_REFRESH = PunishGuiUtil.SLOT_REFRESH;
    public static final int SLOT_SORT = PunishGuiUtil.SLOT_SORT;
    public static final int SLOT_NEXT = PunishGuiUtil.SLOT_NEXT;

    public static void open(Player player, RarUtils plugin, BanHistoryHolder state) {
        List<Punishment> entries = sortedEntries(plugin, state);

        int totalPages = Math.max(1, (int) Math.ceil((double) entries.size() / ENTRIES_PER_PAGE));
        if (state.page >= totalPages) {
            state.page = totalPages - 1;
        }

        String titleKey = switch (state.type) {
            case BAN -> "gui.ban-history-title";
            case MUTE -> "gui.mute-history-title";
            case WARN -> "gui.warn-history-title";
            default -> "gui.ban-history-title";
        };
        String configured = plugin.getPunishMessageService().get(titleKey,
                "player", state.playerName, "page", (state.page + 1) + "/" + totalPages);
        Component title = TextUtil.parseGuiTitle(configured.isBlank()
                ? historyLabel(state.type) + ": " + state.playerName + " &7(" + (state.page + 1) + "/" + totalPages + ")"
                : configured);

        Inventory inv = Bukkit.createInventory(state, 54, title);
        PunishGuiUtil.applyOutline(inv);

        if (entries.isEmpty()) {
            inv.setItem(22, makeItem(Material.BARRIER, "&#E22F2F&lNo History",
                    plugin.getPunishMessageService().get(emptyKey(state.type))));
        } else {
            int start = state.page * ENTRIES_PER_PAGE;
            for (int i = 0; i < ENTRIES_PER_PAGE && (start + i) < entries.size(); i++) {
                inv.setItem(CONTENT_SLOTS[i], buildEntry(plugin, entries.get(start + i)));
            }
        }

        FileConfiguration messages = plugin.getPunishMessageService().config();
        String accent = PunishGuiUtil.accentTag(messages);

        inv.setItem(SLOT_PREV, PunishGuiUtil.arrow(accent, false, state.page > 0));
        inv.setItem(SLOT_NEXT, PunishGuiUtil.arrow(accent, true, state.page + 1 < totalPages));
        inv.setItem(SLOT_REFRESH, PunishGuiUtil.refresh(accent));
        inv.setItem(SLOT_SORT, PunishGuiUtil.historySort(accent, state.sort));
        inv.setItem(SLOT_SEARCH, PunishGuiUtil.search(accent, "History",
                state.search, false));

        player.openInventory(inv);
    }

    private static List<Punishment> sortedEntries(RarUtils plugin, BanHistoryHolder state) {
        String query = state.search == null ? "" : state.search.trim().toLowerCase(Locale.ROOT);
        List<Punishment> entries = plugin.getPunishmentManager()
                .getForPlayer(state.playerUuid)
                .stream()
                .filter(p -> p.getType() == state.type)
                .filter(p -> query.isEmpty()
                        || p.getId().toLowerCase(Locale.ROOT).contains(query)
                        || p.getReason().toLowerCase(Locale.ROOT).contains(query)
                        || p.getStaffName().toLowerCase(Locale.ROOT).contains(query))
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

    public static ItemStack buildEntry(RarUtils plugin, Punishment p) {
        String status = (p.isActive() && !p.isExpired()) ? "&#55FF55Active" : "&7Inactive";
        String expires;
        if (p.isPermanent()) {
            expires = "&#FF5555Permanent";
        } else if (p.isExpired()) {
            expires = "&7Expired";
        } else {
            expires = "&f" + Punishment.formatDuration(p.getRemainingMs());
        }

        List<String> lore = buildEntryLore(plugin, p, expires, status);

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(p.getPlayerUuid()));
            meta.displayName(TextUtil.parseGuiItemName(
                    PunishGuiUtil.accentTag(plugin.getPunishMessageService().config()) + "&l"
                            + p.getType().getDisplay() + " &8| &f" + p.getPlayerName()));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            head.setItemMeta(meta);
        }
        return head;
    }

    private static List<String> buildEntryLore(RarUtils plugin, Punishment p, String expires, String status) {
        FileConfiguration config = plugin.getPunishMessageService().config();
        String accent = PunishGuiUtil.accentTag(config);
        List<String> template = config.getStringList("gui.history.entry-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&8{type}",
                    "&7",
                    accent + "Information:",
                    "&fReason: &7{reason}",
                    "&fStaff: &7{staff}",
                    "&7",
                    accent + "▶ &fDate: &7{date}",
                    accent + "▶ &fExpires: {expires}",
                    accent + "▶ &fStatus: {status}",
                    "&7",
                    accent + "▶ &fID: " + accent + "{id}",
                    "&7"
            );
        }
        List<String> lore = new ArrayList<>(template.size() + 1);
        for (String line : template) {
            lore.add(line
                    .replace("{type}", historyLabel(p.getType()))
                    .replace("{reason}", p.getReason())
                    .replace("{staff}", p.getStaffName())
                    .replace("{date}", p.getFormattedIssuedAt())
                    .replace("{expires}", expires)
                    .replace("{id}", p.getId())
                    .replace("{status}", status));
        }
        lore.add(TextUtil.guiClickLine("to view details"));
        return lore;
    }

    private static String emptyKey(PunishType type) {
        return switch (type) {
            case BAN -> "gui.history.empty.ban";
            case MUTE -> "gui.history.empty.mute";
            case WARN -> "gui.history.empty.warn";
            default -> "gui.history.empty.ban";
        };
    }

    private static String historyLabel(PunishType type) {
        return switch (type) {
            case BAN -> "Ban History";
            case MUTE -> "Mute History";
            case WARN -> "Warn History";
            default -> type.getDisplay() + " History";
        };
    }

    public static ItemStack makeItem(Material mat, String name, String... lore) {
        return PunishGuiUtil.navItem(mat, name, lore.length == 0 ? List.of() : java.util.Arrays.asList(lore));
    }

    public static ItemStack makeItem(Material mat, String name, List<String> lore) {
        return PunishGuiUtil.navItem(mat, name, lore);
    }
}
