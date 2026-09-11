package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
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

public final class DuelSpectateGuiService {

    private static final int PER_PAGE = 45;

    private final RarUtils plugin;
    private final Map<UUID, DuelSpectateSort> sortPreference = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public DuelSpectateGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public DuelSpectateSort sortFor(Player player) {
        return sortPreference.getOrDefault(player.getUniqueId(), DuelSpectateSort.NEWEST);
    }

    public void setSort(Player player, DuelSpectateSort sort) {
        sortPreference.put(player.getUniqueId(), sort);
    }

    public void cycleSort(Player player) {
        sortPreference.put(player.getUniqueId(), sortFor(player).next());
    }

    public void open(Player viewer, int page, String search) {
        DuelSpectatorService spectatorService = plugin.getDuelSpectatorService();
        if (spectatorService == null) {
            return;
        }
        DuelSpectateSort sort = sortFor(viewer);
        List<DuelSpectatorService.SpectateMatch> matches = spectatorService.listMatches(search, sort);
        int pages = Math.max(1, (matches.size() + PER_PAGE - 1) / PER_PAGE);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        FileConfiguration config = plugin.getDuelConfig();
        String title = config.getString("gui.spectate.title", "&8Spectate")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        DuelSpectateHolder holder = new DuelSpectateHolder(safePage, sort, search);
        Inventory inventory = Bukkit.createInventory(holder, 54, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        int from = safePage * PER_PAGE;
        int to = Math.min(from + PER_PAGE, matches.size());
        for (int i = from; i < to; i++) {
            inventory.setItem(i - from, matchHead(matches.get(i)));
        }

        inventory.setItem(config.getInt("gui.spectate.prev-slot", 45), arrow("&#FF0000&lPrevious Page", true));
        inventory.setItem(config.getInt("gui.spectate.search-slot", 46), namedItem(Material.OAK_SIGN,
                "&#FF0000&lSearch",
                List.of("&8Spectate", "&7", "&fFilter by player name", "&7",
                        "&fCurrent: &#FF0000" + (search.isBlank() ? "None" : search),
                        "&7", TextUtil.guiClickLine("to search"))));
        inventory.setItem(config.getInt("gui.spectate.refresh-slot", 47), namedItem(Material.BELL,
                "&#FF0000&lRefresh",
                List.of("&8Spectate", "&7", "&fRefresh match list", "&7", TextUtil.guiClickLine("to refresh"))));
        inventory.setItem(config.getInt("gui.spectate.sort-slot", 48), sortItem(sort));
        inventory.setItem(config.getInt("gui.spectate.next-slot", 49), arrow("&#FF0000&lNext Page", false));

        viewer.openInventory(inventory);
    }

    public DuelSpectatorService.SpectateMatch matchAt(Player viewer, int page, String search, int slot) {
        if (slot < 0 || slot >= PER_PAGE) {
            return null;
        }
        DuelSpectatorService spectatorService = plugin.getDuelSpectatorService();
        if (spectatorService == null) {
            return null;
        }
        List<DuelSpectatorService.SpectateMatch> matches =
                spectatorService.listMatches(search, sortFor(viewer));
        int index = page * PER_PAGE + slot;
        if (index < 0 || index >= matches.size()) {
            return null;
        }
        return matches.get(index);
    }

    private ItemStack matchHead(DuelSpectatorService.SpectateMatch match) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(match.winnerId()));
            meta.displayName(TextUtil.parseGuiItemName("&#FF0000&l" + match.winnerName() + " &7vs &f" + match.loserName()));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Duel",
                    "&7",
                    "&#FFFF00Information:",
                    "&#FFFFFFWinner: &#FF0000" + match.winnerName(),
                    "&#FFFFFFLoser: &f" + match.loserName(),
                    "&7",
                    TextUtil.guiClickLine("to spectate winner"))));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack sortItem(DuelSpectateSort active) {
        String accent = "&#FF0000";
        List<String> lore = new ArrayList<>();
        lore.add("&8Spectate");
        lore.add("&7");
        lore.add(accent + "Settings:");
        for (DuelSpectateSort option : DuelSpectateSort.guiOptions()) {
            lore.add(TextUtil.guiSortOptionLine(accent, option == active, option.shortLabel()));
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to cycle"));
        return namedItem(Material.HOPPER, accent + "&lSort", lore);
    }

    private ItemStack arrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, List.of(
                "&8Navigation", "&7",
                back ? "&fGo to the previous page" : "&fGo to the next page",
                "&7", TextUtil.guiClickLine("to navigate")));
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
}
