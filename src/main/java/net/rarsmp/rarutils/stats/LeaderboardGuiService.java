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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LeaderboardGuiService {

    private static final int MAIN_GUI_SIZE = 27;
    private static final int CATEGORY_GUI_SIZE = 54;

    // Blank spacer line, matching the plugin-wide lore style (&8 header, &7 spacer, themed
    // "Information:" section, arrow detail lines, click line) used by /rtp, /shardshop, etc.
    private static final String BLANK = "&7";

    /** Theme-colored tiny arrow bullet prefixed to each detail line (distinct from CLICK's ▶). */
    private static String bullet(String accent, String text) {
        return accent + "▸ " + text;
    }

    private static final List<Integer> DEFAULT_ENTRY_SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43);

    private static final int DEFAULT_PLAYER = 48;
    private static final int DEFAULT_REFRESH = 49;
    private static final int DEFAULT_SEARCH = 50;
    private static final int DEFAULT_PREV = 45;
    private static final int DEFAULT_NEXT = 53;

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public LeaderboardGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public int entrySlotsPerPage() {
        return entrySlots().size();
    }

    public void openMain(Player viewer) {
        FileConfiguration config = plugin.getLeaderboardsConfig();
        LeaderboardHolder holder = LeaderboardHolder.main();
        Inventory inventory = Bukkit.createInventory(holder, MAIN_GUI_SIZE,
                TextUtil.parseGuiTitle(config.getString("gui.main-title", "Leaderboards")));
        holder.bind(inventory);

        inventory.setItem(4, topPlayersStar());

        for (LeaderboardType type : LeaderboardType.values()) {
            if (shouldSkipType(type)) {
                continue;
            }
            inventory.setItem(type.menuSlot(), categoryButton(viewer, type));
        }

        viewer.openInventory(inventory);
    }

    public void openCategory(Player viewer, LeaderboardType type, int page, String searchQuery) {
        FileConfiguration config = plugin.getLeaderboardsConfig();
        LeaderboardCacheService cache = plugin.getPlayerStatsService().leaderboardCache();
        List<LeaderboardEntry> entries = cache.search(type, searchQuery);

        List<Integer> entrySlots = entrySlots();
        int perPage = entrySlots.size();
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));
        int from = safePage * perPage;

        String title = config.getString("gui.category-title", "{category} ( Page {page} )")
                .replace("{category}", stripColor(type.title()))
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        LeaderboardHolder holder = LeaderboardHolder.category(type, safePage, searchQuery);
        Inventory inventory = Bukkit.createInventory(holder, CATEGORY_GUI_SIZE, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        GuiUtil.applyOutlineFillers(inventory, filler());

        for (int i = 0; i < entrySlots.size(); i++) {
            int absolute = from + i;
            if (absolute >= entries.size()) {
                break;
            }
            LeaderboardEntry entry = entries.get(absolute);
            inventory.setItem(entrySlots.get(i), entryHead(entry, type, absolute + 1));
        }

        inventory.setItem(categorySlot(config, "player-slot", DEFAULT_PLAYER),
                viewerHead(viewer, type));
        inventory.setItem(categorySlot(config, "refresh-slot", DEFAULT_REFRESH),
                namedItem(Material.BELL, "&#FFD700&lRefresh", infoLore(
                        "&#FFD700", "to refresh", "Reload leaderboard data")));
        inventory.setItem(categorySlot(config, "search-slot", DEFAULT_SEARCH), searchItem(searchQuery));
        inventory.setItem(categorySlot(config, "prev-slot", DEFAULT_PREV),
                arrow("&#55AAFF&lPrevious Page", true));
        inventory.setItem(categorySlot(config, "next-slot", DEFAULT_NEXT),
                arrow("&#55AAFF&lNext Page", false));

        viewer.openInventory(inventory);
    }

    public int searchSlot() {
        return categorySlot(plugin.getLeaderboardsConfig(), "search-slot", DEFAULT_SEARCH);
    }

    public int playerSlot() {
        return categorySlot(plugin.getLeaderboardsConfig(), "player-slot", DEFAULT_PLAYER);
    }

    public int refreshSlot() {
        return categorySlot(plugin.getLeaderboardsConfig(), "refresh-slot", DEFAULT_REFRESH);
    }

    public int prevSlot() {
        return categorySlot(plugin.getLeaderboardsConfig(), "prev-slot", DEFAULT_PREV);
    }

    public int nextSlot() {
        return categorySlot(plugin.getLeaderboardsConfig(), "next-slot", DEFAULT_NEXT);
    }

    private List<Integer> entrySlots() {
        FileConfiguration config = plugin.getLeaderboardsConfig();
        List<Integer> configured = config.getIntegerList("gui.category.content-slots");
        if (configured.isEmpty()) {
            configured = config.getIntegerList("gui.content-slots");
        }
        if (configured.isEmpty()) {
            return DEFAULT_ENTRY_SLOTS;
        }
        List<Integer> valid = new ArrayList<>();
        for (int slot : configured) {
            if (slot >= 0 && slot < CATEGORY_GUI_SIZE) {
                valid.add(slot);
            }
        }
        return valid.isEmpty() ? DEFAULT_ENTRY_SLOTS : valid;
    }

    private int categorySlot(FileConfiguration config, String key, int defaultSlot) {
        int configured = config.getInt("gui.category." + key, config.getInt("gui." + key, defaultSlot));
        if (configured < 0 || configured >= CATEGORY_GUI_SIZE) {
            if (configured != defaultSlot) {
                plugin.getLogger().warning("Leaderboards category slot '" + key + "' is "
                        + configured + " but the category menu only has " + CATEGORY_GUI_SIZE
                        + " slots — using slot " + defaultSlot);
            }
            return defaultSlot;
        }
        return configured;
    }

    private ItemStack topPlayersStar() {
        LeaderboardCacheService cache = plugin.getPlayerStatsService().leaderboardCache();
        List<String> lore = new ArrayList<>();
        lore.add("&8Leaderboard");
        lore.add(BLANK);
        lore.add("&#FFD700Top Players:");
        for (LeaderboardType type : LeaderboardType.values()) {
            if (shouldSkipType(type)) {
                continue;
            }
            List<LeaderboardEntry> top = cache.entries(type);
            if (top.isEmpty()) {
                continue;
            }
            LeaderboardEntry entry = top.getFirst();
            // Unified gold arrow, category-colored label, white name, category-colored value.
            lore.add(bullet("&#FFD700", type.accentColor() + type.loreLabel()
                    + "&8: &f" + entry.name() + " " + type.accentColor() + entry.displayValue()));
        }
        lore.add(BLANK);
        lore.add("&#FFD700Click a leaderboard below to view the full ranking");
        return namedItem(Material.NETHER_STAR, "&#FFD700&lTop Players", lore);
    }

    private ItemStack categoryButton(Player viewer, LeaderboardType type) {
        LeaderboardCacheService cache = plugin.getPlayerStatsService().leaderboardCache();
        String accent = type.accentColor();
        List<String> lore = new ArrayList<>();
        lore.add("&8Leaderboard");
        lore.add(BLANK);
        lore.add(accent + "Top Players:");

        List<LeaderboardEntry> top = cache.entries(type);
        for (int i = 0; i < 10 && i < top.size(); i++) {
            LeaderboardEntry entry = top.get(i);
            lore.add(bullet(accent, "&f#" + (i + 1) + " " + entry.name()
                    + " " + accent + entry.displayValue()));
        }

        lore.add(BLANK);
        lore.add(accent + "Your Stats:");
        int rank = cache.rank(type, viewer.getUniqueId());
        if (rank > 0) {
            LeaderboardEntry self = cache.entryAt(type, rank);
            lore.add(bullet(accent, "&fRank: " + accent + "#" + rank));
            lore.add(bullet(accent, "&f" + type.loreLabel() + ": " + accent
                    + (self != null ? self.displayValue() : "0")));
            lore.add(bullet(accent, "&fProgress: " + accent
                    + progressPercent(cache, type, viewer.getUniqueId()) + "%"));
        } else {
            lore.add(bullet(accent, "&fRank: &#888888Not Ranked"));
        }
        lore.add(BLANK);
        lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to view");

        return namedItem(type.icon(), type.title(), lore);
    }

    private ItemStack viewerHead(Player viewer, LeaderboardType type) {
        LeaderboardCacheService cache = plugin.getPlayerStatsService().leaderboardCache();
        String accent = type.accentColor();
        int rank = cache.rank(type, viewer.getUniqueId());
        LeaderboardEntry self = rank > 0 ? cache.entryAt(type, rank) : null;
        String displayName = viewer.getName();
        String statValue = self != null ? self.displayValue() : "—";
        String rankLine = rank > 0 ? accent + "#" + rank : "&#888888Not ranked";

        List<String> lore = new ArrayList<>();
        lore.add("&8Your Stats");
        lore.add(BLANK);
        lore.add(accent + "Statistics:");
        lore.add(bullet(accent, "&f" + type.loreLabel() + ": " + accent + statValue));
        lore.add(bullet(accent, "&fRank: " + rankLine));

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(viewer);
            meta.displayName(TextUtil.parseGuiItemName(accent + displayName));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack entryHead(LeaderboardEntry entry, LeaderboardType type, int rank) {
        String accent = type.accentColor();
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(entry.uuid()));
            meta.displayName(TextUtil.parseGuiItemName(accent + entry.name()));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Leaderboard",
                    BLANK,
                    accent + "Player Stats:",
                    bullet(accent, "&fRank: " + accent + "#" + rank),
                    bullet(accent, "&f" + type.loreLabel() + ": " + accent + entry.displayValue()))));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack searchItem(String query) {
        String accent = "&#55AAFF";
        List<String> lore = new ArrayList<>();
        lore.add("&8Leaderboard");
        lore.add(BLANK);
        lore.add(accent + "Information:");
        if (query == null || query.isBlank()) {
            lore.add(bullet(accent, "&fSearch player names"));
        } else {
            lore.add(bullet(accent, "&fQuery: " + accent + query));
            lore.add(bullet(accent, "&fClear the sign to reset"));
        }
        lore.add(BLANK);
        lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to search");
        return namedItem(Material.OAK_SIGN, "&#55AAFF&lSearch", lore);
    }

    private ItemStack arrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, infoLore(
                "&#55AAFF", back ? "to go back" : "to continue",
                back ? "Go to the previous page" : "Go to the next page"));
    }

    private boolean shouldSkipType(LeaderboardType type) {
        if (type == LeaderboardType.BALANCE && !plugin.getFeatureManager().isEnabled("economy")) {
            return true;
        }
        return type == LeaderboardType.SHARDS && !plugin.getFeatureManager().isEnabled("shardshop");
    }

    private static String progressPercent(LeaderboardCacheService cache, LeaderboardType type, UUID uuid) {
        int rank = cache.rank(type, uuid);
        if (rank <= 0) {
            return "0";
        }
        LeaderboardEntry self = cache.entryAt(type, rank);
        LeaderboardEntry top = cache.entryAt(type, 1);
        if (self == null || top == null || top.sortValue() <= 0.0) {
            return "100";
        }
        int pct = (int) Math.min(100, Math.round((self.sortValue() / top.sortValue()) * 100.0));
        return String.valueOf(Math.max(0, pct));
    }

    private static List<String> infoLore(String accent, String clickAction, String... lines) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Leaderboard");
        lore.add(BLANK);
        lore.add(accent + "Information:");
        for (String line : lines) {
            lore.add(bullet(accent, line.startsWith("&") ? line : "&f" + line));
        }
        if (clickAction != null && !clickAction.isBlank()) {
            lore.add(BLANK);
            lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00" + clickAction);
        }
        return lore;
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
        Material material = Material.matchMaterial(
                plugin.getLeaderboardsConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of());
    }

    private static String stripColor(String input) {
        return input.replaceAll("(?i)(&#[0-9a-f]{6}|&[0-9a-fk-or])", "").replace("&l", "");
    }
}
