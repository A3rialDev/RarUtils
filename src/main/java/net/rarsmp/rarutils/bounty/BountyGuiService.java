package net.rarsmp.rarutils.bounty;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BountyGuiService {

    private static final int GUI_SIZE = 54;
    private static final List<Integer> DEFAULT_ENTRY_SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43);

    private static final SimpleDateFormat UPDATED = new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH);

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public BountyGuiService(RarUtils plugin) {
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

    public void open(Player viewer, int page, String searchQuery) {
        BountyService bounties = plugin.getBountyService();
        if (bounties == null) {
            return;
        }
        FileConfiguration config = plugin.getBountiesConfig();
        List<BountyEntry> entries = bounties.search(searchQuery);
        List<Integer> entrySlots = entrySlots();
        int perPage = entrySlots.size();
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));
        int from = safePage * perPage;

        String title = config.getString("gui.title", "&8Bounties &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        BountyHolder holder = new BountyHolder(safePage, searchQuery);
        Inventory inventory = Bukkit.createInventory(holder, GUI_SIZE, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());

        EconomyService economy = plugin.getEconomyService();
        for (int i = 0; i < entrySlots.size(); i++) {
            int absolute = from + i;
            if (absolute >= entries.size()) {
                break;
            }
            BountyEntry entry = entries.get(absolute);
            inventory.setItem(entrySlots.get(i), entryHead(entry, economy, absolute + 1));
        }

        inventory.setItem(slot(config, "refresh-slot", 4),
                namedItem(Material.NETHER_STAR, "&#FF5555&lRefresh", loreBlock(
                        "Reload bounty data", "to refresh")));
        inventory.setItem(slot(config, "search-slot", 49), searchItem(searchQuery));
        inventory.setItem(slot(config, "prev-slot", 48), arrow("&#FF5555&lPrevious Page", true));
        inventory.setItem(slot(config, "next-slot", 50), arrow("&#FF5555&lNext Page", false));

        viewer.openInventory(inventory);
    }

    public int searchSlot() {
        return slot(plugin.getBountiesConfig(), "search-slot", 49);
    }

    public int refreshSlot() {
        return slot(plugin.getBountiesConfig(), "refresh-slot", 4);
    }

    public int prevSlot() {
        return slot(plugin.getBountiesConfig(), "prev-slot", 48);
    }

    public int nextSlot() {
        return slot(plugin.getBountiesConfig(), "next-slot", 50);
    }

    private List<Integer> entrySlots() {
        List<Integer> configured = plugin.getBountiesConfig().getIntegerList("gui.content-slots");
        if (configured.isEmpty()) {
            return DEFAULT_ENTRY_SLOTS;
        }
        List<Integer> valid = new ArrayList<>();
        for (int slot : configured) {
            if (slot >= 0 && slot < GUI_SIZE) {
                valid.add(slot);
            }
        }
        return valid.isEmpty() ? DEFAULT_ENTRY_SLOTS : valid;
    }

    private int slot(FileConfiguration config, String key, int fallback) {
        return config.getInt("gui." + key, fallback);
    }

    private ItemStack entryHead(BountyEntry entry, EconomyService economy, int rank) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(entry.targetUuid()));
            meta.displayName(TextUtil.parseGuiItemName(rankColor(rank) + "&l#" + rank + " &#FFFFFF" + entry.targetName()));
            String amount = economy != null ? economy.format(entry.amount()) : String.valueOf(entry.amount());
            List<String> lore = List.of(
                    "&8Bounties",
                    "&7",
                    "&#FF5555Information:",
                    "&#FFFFFFBounty: &#55FF55" + amount,
                    "&#FFFFFFUpdated: &#AAAAAA" + formatUpdated(entry.updatedAtMillis()),
                    "&7",
                    "&#AAAAAAKill this player to claim");
            meta.lore(TextUtil.parseGuiLoreList(lore));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack searchItem(String query) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Bounties");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        if (query == null || query.isBlank()) {
            lore.add("&#FFFFFFSearch player names");
        } else {
            lore.add("&#FFFFFFQuery: &#55FF55" + query);
            lore.add("&#AAAAAAClear sign to reset");
        }
        lore.add("&7");
        lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to search");
        return namedItem(Material.OAK_SIGN, "&#55AAFF&lSearch", lore);
    }

    private ItemStack arrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, List.of(
                "&8Bounties",
                "&7",
                "&#FF5555Information:",
                back ? "&fGo to the previous page" : "&fGo to the next page",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to navigate"));
    }

    private static String formatUpdated(long millis) {
        if (millis <= 0L) {
            return "Unknown";
        }
        return UPDATED.format(new Date(millis));
    }

    private static String rankColor(int rank) {
        return switch (rank) {
            case 1 -> "&#FFD700";
            case 2 -> "&#C0C0C0";
            case 3 -> "&#CD7F32";
            default -> "&#FF5555";
        };
    }

    private static List<String> loreBlock(String info, String clickAction) {
        return List.of(
                "&8Bounties",
                "&7",
                "&#FF5555Information:",
                "&f" + info,
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00" + clickAction);
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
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

    private ItemStack filler() {
        Material material = Material.matchMaterial(
                plugin.getBountiesConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of());
    }
}
