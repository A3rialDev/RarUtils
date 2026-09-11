package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Shared coinflip-style layout for punishment GUIs. */
public final class PunishGuiUtil {

    public static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    public static final int ENTRIES_PER_PAGE = CONTENT_SLOTS.length;

    /** Bottom row: first slot = previous, middle = refresh, last = next. */
    public static final int SLOT_PREV = 45;
    public static final int SLOT_SEARCH = 47;
    public static final int SLOT_SORT = 48;
    public static final int SLOT_REFRESH = 49;
    public static final int SLOT_FILTER = 51;
    public static final int SLOT_NEXT = 53;

    private PunishGuiUtil() {
    }

    public static void applyOutline(Inventory inventory) {
        GuiUtil.applyOutlineFillers(inventory, GuiUtil.filler(Material.BLACK_STAINED_GLASS_PANE));
    }

    public static int contentIndex(int slot) {
        for (int i = 0; i < CONTENT_SLOTS.length; i++) {
            if (CONTENT_SLOTS[i] == slot) {
                return i;
            }
        }
        return -1;
    }

    public static ItemStack navItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (lore != null && !lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack backItem(RarUtils plugin) {
        return GuiCloseItems.build(plugin.getCommonGuiConfig().getConfigurationSection("close-item"));
    }

    public static List<String> applyTokens(List<String> lines, String... pairs) {
        List<String> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            String value = line;
            for (int i = 0; i + 1 < pairs.length; i += 2) {
                value = value.replace(pairs[i], pairs[i + 1]);
            }
            result.add(value);
        }
        return result;
    }

    public static String accent(FileConfiguration config) {
        return accentTag(config);
    }

    public static String accentTag(FileConfiguration config) {
        String raw = config.getString("gui.history.accent", null);
        if (raw == null || raw.isBlank()) {
            raw = config.getString("accent", "&#F29348");
        }
        if (raw.startsWith("&#")) {
            return raw;
        }
        if (raw.startsWith("#")) {
            return "&#" + raw.substring(1);
        }
        return "&#" + raw;
    }

    public static String clickLine(String action) {
        return TextUtil.guiClickLine(action);
    }

    public static ItemStack arrow(String accent, boolean forward, boolean enabled) {
        String name = enabled
                ? accent + "&l" + (forward ? "Next Page" : "Previous Page")
                : "&8" + (forward ? "Next Page" : "Previous Page");
        List<String> lore = new ArrayList<>();
        lore.add("&8Navigation");
        lore.add("&7");
        if (enabled) {
            lore.add(accent + "Information:");
            lore.add("&#FFFFFF" + (forward ? "Go to the next page" : "Go to the previous page"));
            lore.add("&7");
            lore.add(TextUtil.guiClickLine("to navigate"));
        } else {
            lore.add("&#888888Information:");
            lore.add("&#FFFFFF" + (forward
                    ? "You are on the last page"
                    : "You are on the first page"));
            lore.add("&7");
            lore.add("&#888888▶ &f" + (forward ? "No newer pages" : "No older pages"));
        }
        return navItem(Material.ARROW, name, lore);
    }

    public static ItemStack refresh(String accent) {
        return navItem(Material.BELL, accent + "&lRefresh", List.of(
                "&8Refresh",
                "&7",
                accent + "Information:",
                "&#FFFFFFReload the latest data",
                "&7",
                TextUtil.guiClickLine("to refresh")
        ));
    }

    public static ItemStack search(String accent, String category, String query, boolean clearable) {
        List<String> lore = new ArrayList<>();
        lore.add("&8" + category);
        lore.add("&7");
        lore.add(accent + "Information:");
        lore.add("&#FFFFFFSearch by " + searchHint(category));
        String current = query == null || query.isBlank() ? "None" : query;
        lore.add("&#FFFFFFCurrent: " + accent + current);
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to search"));
        if (clearable) {
            lore.add("&#FF5555▶ &#FF5555&l&nRIGHT-CLICK&r &#FF5555to clear");
        }
        return navItem(Material.OAK_SIGN, accent + "&lSearch", lore);
    }

    public static ItemStack historySort(String accent, PunishHistorySort active) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Sort");
        lore.add("&7");
        lore.add(accent + "Settings:");
        for (PunishHistorySort option : PunishHistorySort.guiOptions()) {
            lore.add(TextUtil.guiSortOptionLine(accent, option == active, option.shortLabel()));
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to cycle"));
        return navItem(Material.HOPPER, accent + "&lSort", lore);
    }

    public static ItemStack typeFilterSort(String accent, PunishType active) {
        Material material = active == null ? Material.HOPPER : active.getBadge();
        List<String> lore = new ArrayList<>();
        lore.add("&8Sort");
        lore.add("&7");
        lore.add(accent + "Settings:");
        lore.add(TextUtil.guiSortOptionLine(accent, active == null, "All Types"));
        for (PunishType type : PunishType.guiFilterOptions()) {
            lore.add(TextUtil.guiSortOptionLine(accent, type == active, type.getDisplay()));
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to cycle"));
        return navItem(material, accent + "&lSort", lore);
    }

    public static ItemStack activeToggle(String accent, boolean activeOnly) {
        Material material = activeOnly ? Material.LIME_DYE : Material.GRAY_DYE;
        String name = activeOnly ? "&#55FF55&lActive Only" : accent + "&lAll Punishments";
        String status = activeOnly ? "Active only" : "All punishments";
        return navItem(material, name, List.of(
                "&8Filter",
                "&7",
                accent + "Information:",
                "&#FFFFFFShow active or all punishments",
                "&#FFFFFFCurrent: " + accent + status,
                "&7",
                TextUtil.guiClickLine("to toggle")
        ));
    }

    private static String searchHint(String category) {
        return switch (category.toLowerCase()) {
            case "punishments" -> "player name";
            case "history" -> "identifier, reason, or staff";
            case "bans" -> "player, identifier, or reason";
            default -> "name or identifier";
        };
    }
}
