package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SusGuiService {

    private static final int PER_PAGE = 28;
    private static final int MAX_FLAG_LINES = 8;

    private final RarUtils plugin;

    public SusGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, int page) {
        List<SuspicionService.SuspicionEntry> entries = plugin.getSuspicionService().sortedEntries();
        List<UUID> ids = entries.stream().map(SuspicionService.SuspicionEntry::playerId).toList();
        int totalPages = Math.max(1, (int) Math.ceil(ids.size() / (double) PER_PAGE));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        FileConfiguration config = plugin.getSusConfig();
        List<Integer> contentSlots = config.getIntegerList("gui.content-slots");
        if (contentSlots.isEmpty()) {
            contentSlots = List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25,
                    28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43);
        }

        String title = config.getString("gui.title", "&8Suspicious Players &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));
        SusHolder holder = new SusHolder(safePage, ids, contentSlots);
        Inventory inventory = Bukkit.createInventory(holder, config.getInt("gui.size", 54), TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        GuiUtil.applyOutlineFillers(inventory, filler());

        int start = safePage * contentSlots.size();
        for (int i = 0; i < contentSlots.size() && start + i < entries.size(); i++) {
            SuspicionService.SuspicionEntry entry = entries.get(start + i);
            inventory.setItem(contentSlots.get(i), head(entry));
        }

        inventory.setItem(config.getInt("gui.refresh-slot", 49),
                named(Material.NETHER_STAR, "&#FFD700&lRefresh", susLore("Information", "Reload flagged players", "refresh")));
        inventory.setItem(config.getInt("gui.prev-slot", 48),
                named(Material.ARROW, "&#FFD700&lPrevious Page", susLore("Information", "Go to the previous page", "navigate")));
        inventory.setItem(config.getInt("gui.next-slot", 50),
                named(Material.ARROW, "&#FFD700&lNext Page", susLore("Information", "Go to the next page", "navigate")));
        viewer.openInventory(inventory);
    }

    private ItemStack head(SuspicionService.SuspicionEntry entry) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta == null) {
            return item;
        }

        OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.playerId());
        meta.setOwningPlayer(offline);

        Player online = Bukkit.getPlayer(entry.playerId());
        boolean isOnline = online != null && online.isOnline();
        boolean canTp = plugin.getSuspicionService().canTeleportTo(entry.playerId());
        SuspicionService suspicion = plugin.getSuspicionService();
        int totalScore = suspicion.totalScore(entry);
        String riskTag = suspicion.formatRiskBesideName(entry);

        int maxScore = suspicion.maxScore();
        meta.displayName(TextUtil.parseGuiItemName(
                (isOnline ? "&#55FF55" : "&#888888") + "&l" + entry.playerName()
                        + " " + riskTag));

        List<String> lore = new ArrayList<>();
        lore.add("&8Suspicious");
        lore.add("&7");
        lore.add("&#FFD700Score:");
        lore.add("&#FFFFFF(" + totalScore + "/" + maxScore + ")");
        lore.add("&7");
        lore.add("&#FFD700Status:");
        lore.add(isOnline ? "&#55FF55Online" : "&#888888Offline");
        lore.add("&7");
        String lastFlag = entry.lastReason();
        if (!lastFlag.isBlank()) {
            lore.add("&#FFD700Last:");
            lore.add("&#FFFFFF" + lastFlag);
            lore.add("&7");
        }
        lore.add("&#FFD700Flags:");
        Map<String, Integer> flagCounts = new LinkedHashMap<>();
        Map<String, Integer> flagScores = new LinkedHashMap<>();
        for (String reason : entry.reasons()) {
            flagCounts.merge(reason, 1, Integer::sum);
            flagScores.putIfAbsent(reason, suspicion.scoreForReason(reason));
        }
        int shown = 0;
        for (Map.Entry<String, Integer> flag : flagCounts.entrySet()) {
            if (shown >= MAX_FLAG_LINES) {
                lore.add("&#888888  +" + (flagCounts.size() - shown) + " more...");
                break;
            }
            String count = flag.getValue() > 1 ? " &#FFD700x" + flag.getValue() : "";
            lore.add("&#FFFFFF• " + flag.getKey() + count
                    + " &#888888— &#FFFFFF(" + flagScores.get(flag.getKey()) + "/" + maxScore + ")");
            shown++;
        }
        lore.add("&7");
        lore.add("&#FFD700Flagged for:");
        lore.add("&#FFFFFF" + plugin.getSuspicionService().formatDuration(entry.secondsFlagged()));
        lore.add("&7");
        if (canTp) {
            lore.add(TextUtil.guiClickLine("to teleport"));
        } else if (!isOnline) {
            lore.add("&#888888Cannot teleport (offline)");
        } else {
            lore.add("&#888888Cannot teleport (banned)");
        }

        meta.lore(TextUtil.parseGuiLoreList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private static List<String> susLore(String label, String value, String clickAction) {
        return List.of(
                "&8Suspicious",
                "&7",
                "&#FFD700" + label + ":",
                "&#FFFFFF" + value,
                "&7",
                TextUtil.guiClickLine("to " + clickAction));
    }

    private ItemStack filler() {
        return named(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
    }

    private ItemStack named(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }
}
