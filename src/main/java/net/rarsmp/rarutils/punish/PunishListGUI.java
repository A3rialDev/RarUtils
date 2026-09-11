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
import java.util.List;

public class PunishListGUI {

    public static final int ENTRIES_PER_PAGE = PunishGuiUtil.ENTRIES_PER_PAGE;
    public static final int SLOT_PREV = PunishGuiUtil.SLOT_PREV;
    public static final int SLOT_SEARCH = PunishGuiUtil.SLOT_SEARCH;
    public static final int SLOT_REFRESH = PunishGuiUtil.SLOT_REFRESH;
    public static final int SLOT_SORT = PunishGuiUtil.SLOT_SORT;
    public static final int SLOT_ACTIVE_TOGGLE = PunishGuiUtil.SLOT_FILTER;
    public static final int SLOT_NEXT = PunishGuiUtil.SLOT_NEXT;

    private PunishListGUI() {}

    public static void open(Player viewer, RarUtils plugin, PunishListHolder state) {
        List<Punishment> entries = plugin.getPunishmentManager()
                .query(state.filterType, state.activeOnly, state.search);

        int totalPages = Math.max(1, (int) Math.ceil(entries.size() / (double) ENTRIES_PER_PAGE));
        if (state.page >= totalPages) {
            state.page = totalPages - 1;
        }
        if (state.page < 0) {
            state.page = 0;
        }

        Component title = TextUtil.parseGuiTitle("Punishments &7(" + (state.page + 1) + "/" + totalPages + ")");
        Inventory inv = Bukkit.createInventory(state, 54, title);
        state.setInventory(inv);
        PunishGuiUtil.applyOutline(inv);

        int start = state.page * ENTRIES_PER_PAGE;
        int end = Math.min(start + ENTRIES_PER_PAGE, entries.size());
        for (int i = start; i < end; i++) {
            inv.setItem(PunishGuiUtil.CONTENT_SLOTS[i - start], buildEntry(plugin, entries.get(i)));
        }

        FileConfiguration messages = plugin.getPunishMessageService().config();
        String accent = PunishGuiUtil.accentTag(messages);

        inv.setItem(SLOT_PREV, PunishGuiUtil.arrow(accent, false, state.page > 0));
        inv.setItem(SLOT_NEXT, PunishGuiUtil.arrow(accent, true, state.page + 1 < totalPages));
        inv.setItem(SLOT_REFRESH, PunishGuiUtil.refresh(accent));
        inv.setItem(SLOT_SORT, PunishGuiUtil.typeFilterSort(accent, state.filterType));
        inv.setItem(SLOT_ACTIVE_TOGGLE, PunishGuiUtil.activeToggle(accent, state.activeOnly));
        inv.setItem(SLOT_SEARCH, PunishGuiUtil.search(accent, "Punishments", state.search, true));

        viewer.openInventory(inv);
    }

    private static ItemStack buildEntry(RarUtils plugin, Punishment p) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(p.getPlayerUuid()));

        String status = p.isActive() && !p.isExpired() ? "&#55FF55Active" : "&7Expired";
        meta.displayName(TextUtil.parseGuiItemName(
                "&f" + p.getPlayerName() + " &8| " + p.getType().getColor() + p.getType().getDisplay()));

        FileConfiguration config = plugin.getPunishMessageService().config();
        String accent = PunishGuiUtil.accentTag(config);
        List<String> template = config.getStringList("gui.list.entry-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&8{type}",
                    "&7",
                    accent + "Information:",
                    "&fReason: &7{reason}",
                    "&fStaff: &7{staff}",
                    "&7",
                    accent + "▶ &fIssued: &7{issued}",
                    accent + "▶ &fExpires: {expires}",
                    accent + "▶ &fStatus: {status}",
                    "&7",
                    accent + "▶ &fID: " + accent + "{id}",
                    "&7"
            );
        }
        List<String> lore = new ArrayList<>(template.size() + 2);
        for (String line : template) {
            lore.add(line
                    .replace("{type}", p.getType().getDisplay())
                    .replace("{reason}", p.getReason())
                    .replace("{staff}", p.getStaffName())
                    .replace("{issued}", p.getFormattedIssuedAt())
                    .replace("{expires}", p.getFormattedExpiresAt())
                    .replace("{status}", status)
                    .replace("{id}", p.getId()));
        }
        lore.add(TextUtil.guiClickLine("for quick info"));
        lore.add("&#FF5555▶ &#FF5555&l&nRIGHT-CLICK&r &#FF5555to revoke");
        meta.lore(TextUtil.parseGuiLoreList(lore));
        skull.setItemMeta(meta);
        return skull;
    }

    public static PunishType nextFilter(PunishType current) {
        if (current == null) {
            return PunishType.BAN;
        }
        return switch (current) {
            case BAN -> PunishType.MUTE;
            case MUTE -> PunishType.WARN;
            case WARN -> PunishType.KICK;
            case KICK -> null;
            default -> null;
        };
    }
}
