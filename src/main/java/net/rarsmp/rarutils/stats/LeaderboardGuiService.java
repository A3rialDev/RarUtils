package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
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

public final class LeaderboardGuiService {

    private static final List<Integer> ENTRY_SLOTS = List.of(11, 12, 13, 14, 15, 20, 21, 22, 23, 24);

    private final RarUtils plugin;

    public LeaderboardGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, LeaderboardType type, int page) {
        FileConfiguration config = plugin.getLeaderboardsConfig();
        int perPage = ENTRY_SLOTS.size();
        List<PlayerStats> top = plugin.getPlayerStatsService().top(type, 100);
        int pages = Math.max(1, (top.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));
        int from = safePage * perPage;

        String title = config.getString("gui.title", "&8Leaderboards")
                .replace("{category}", stripColor(type.title()))
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        LeaderboardHolder holder = new LeaderboardHolder(type, safePage);
        Inventory inventory = Bukkit.createInventory(holder, 54, TextUtil.parse(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());

        for (int i = 0; i < ENTRY_SLOTS.size(); i++) {
            int absolute = from + i;
            if (absolute >= top.size()) {
                break;
            }
            PlayerStats entry = top.get(absolute);
            int rank = absolute + 1;
            inventory.setItem(ENTRY_SLOTS.get(i), entryHead(entry, type, rank));
        }

        inventory.setItem(config.getInt("gui.refresh-slot", 4), namedItem(Material.BELL,
                "&#FFD700&lRefresh", List.of(
                        "&8Leaderboards",
                        "&7",
                        "&#FFD700Information:",
                        "&fRefresh the leaderboard",
                        "&7",
                        "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to refresh")));

        inventory.setItem(config.getInt("gui.sort-slot", 49), sortItem(type, config));

        inventory.setItem(config.getInt("gui.prev-slot", 48), arrow("&#FFD700&lPrevious Page", true));
        inventory.setItem(config.getInt("gui.next-slot", 50), arrow("&#FFD700&lNext Page", false));

        viewer.openInventory(inventory);
    }

    public int sortSlot() {
        return plugin.getLeaderboardsConfig().getInt("gui.sort-slot", 49);
    }

    public int refreshSlot() {
        return plugin.getLeaderboardsConfig().getInt("gui.refresh-slot", 4);
    }

    private ItemStack sortItem(LeaderboardType active, FileConfiguration config) {
        String accent = config.getString("sort-accent", "&#55AAFF");
        List<String> lore = new ArrayList<>();
        lore.add("&8Leaderboards");
        lore.add("&7");
        lore.add(accent + "Current category:");
        for (LeaderboardType type : LeaderboardType.values()) {
            if (type == active) {
                lore.add(accent + "▶ " + accent + type.loreLabel());
            } else {
                lore.add("&#AAAAAA▶ &#AAAAAA" + type.loreLabel());
            }
        }
        lore.add("&7");
        lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to cycle");
        return namedItem(Material.HOPPER, "&#55AAFF&lSort Leaderboard", lore);
    }

    private ItemStack entryHead(PlayerStats entry, LeaderboardType type, int rank) {
        String value = plugin.getPlayerStatsService().formatValue(type, entry);
        String rankColor = switch (rank) {
            case 1 -> "&#FFD700";
            case 2 -> "&#C0C0C0";
            case 3 -> "&#CD7F32";
            default -> "&#AAAAAA";
        };
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(entry.uuid()));
            meta.displayName(TextUtil.parseGuiItemName(rankColor + "&l#" + rank + " &#FFFFFF" + entry.name()));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Leaderboard",
                    "&7",
                    "&#55AAFFInformation:",
                    "&#FFFFFF" + type.loreLabel() + ": &#55FF55" + value)));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack arrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, List.of(
                "&8Navigation",
                "&7",
                "&#FFD700Information:",
                back ? "&fGo to the previous page" : "&fGo to the next page",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to navigate"));
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler() {
        return namedItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
    }

    private static String stripColor(String input) {
        return input.replaceAll("(?i)(&#[0-9a-f]{6}|&[0-9a-fk-or])", "").replace("&l", "");
    }
}
