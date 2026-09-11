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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelGuiService {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public DuelGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public void openQueue(Player player) {
        FileConfiguration config = plugin.getDuelConfig();
        DuelService service = plugin.getDuelService();
        int size = config.getInt("gui.queue.size", 27);
        DuelHolder holder = new DuelHolder(DuelHolder.View.QUEUE);
        String titleRaw = config.getString("gui.queue.title", "Duel Queue");
        Inventory inventory = Bukkit.createInventory(holder, size,
                TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        boolean queued = service != null && service.isQueued(player.getUniqueId());
        int waiting = service != null ? service.queueSize() : 0;
        Optional<DuelArena> arenaOpt = service != null ? service.displayArena() : Optional.empty();
        String region = arenaOpt.map(DuelArena::displayRegion).orElse("EU WEST");
        String biome = arenaOpt.map(DuelArena::biomeLabel).orElse("plains");
        String arenaName = arenaOpt.map(DuelArena::name).orElse("default");

        int cancelSlot = config.getInt("gui.queue.cancel-slot", 10);
        int statsSlot = config.getInt("gui.queue.stats-slot", 12);
        int queueSlot = config.getInt("gui.queue.queue-slot", 13);
        int regionSlot = config.getInt("gui.queue.region-slot", 14);
        int confirmSlot = config.getInt("gui.queue.confirm-slot", 16);

        inventory.setItem(cancelSlot, namedItem(Material.RED_STAINED_GLASS_PANE,
                config.getString("gui.queue.cancel.name", "&#FF5555&lCancel"),
                replaceLore(config.getStringList("gui.queue.cancel.lore"), player, waiting, region, biome, arenaName)));

        inventory.setItem(statsSlot, buildStatsBell(player));

        inventory.setItem(queueSlot, namedItem(Material.COMPASS,
                config.getString("gui.queue.compass.name", "&#FF0000&lQueue"),
                buildQueueLore(player, waiting, region, biome, arenaName)));

        inventory.setItem(regionSlot, namedItem(Material.CHEST,
                config.getString("gui.queue.region.name", "&#AAAAAA&lRegion"),
                replaceLore(config.getStringList("gui.queue.region.lore"), player, waiting, region, biome, arenaName)));

        List<String> joinLore = replaceLore(config.getStringList("gui.queue.join.lore"), player, waiting, region, biome, arenaName);
        String confirmName = queued
                ? config.getString("gui.queue.queued.name", "&#FF0000&lIn Queue")
                : config.getString("gui.queue.join.name", "&#55FF55&lJoin Queue");
        inventory.setItem(confirmSlot, namedItem(Material.LIME_STAINED_GLASS_PANE, confirmName, joinLore));

        player.openInventory(inventory);
    }

    private ItemStack buildStatsBell(Player player) {
        FileConfiguration config = plugin.getDuelConfig();
        DuelStatsService stats = plugin.getDuelStatsService();
        int wins = stats != null ? stats.wins(player.getUniqueId()) : 0;
        int losses = stats != null ? stats.losses(player.getUniqueId()) : 0;
        int percent = stats != null ? stats.winPercent(player.getUniqueId()) : 50;
        List<String> lore = replaceLore(config.getStringList("gui.queue.stats.lore"), player, 0, "", "", "");
        List<String> resolved = new ArrayList<>();
        for (String line : lore) {
            resolved.add(line
                    .replace("{wins}", String.valueOf(wins))
                    .replace("{losses}", String.valueOf(losses))
                    .replace("{percent}", String.valueOf(percent)));
        }
        return namedItem(Material.BELL,
                config.getString("gui.queue.stats.name", "&#FF0000&lStatistics"),
                resolved.isEmpty()
                        ? List.of("&8Duels", "&7", "&#FF0000Information:", "&#FFFFFFYour duel win/loss record",
                        "&7", "&#FF0000Statistics:", "&#FF0000● &#FFFFFFWins: &#55FF55" + wins,
                        "&#FF0000● &#FFFFFFLosses: &#FF5555" + losses,
                        "&#FF0000● &#FFFFFFWin rate: &#FFFF55" + percent + "%")
                        : resolved);
    }

    private List<String> buildQueueLore(Player player, int waiting, String region, String biome, String arenaName) {
        FileConfiguration config = plugin.getDuelConfig();
        List<String> lore = new ArrayList<>(replaceLore(
                config.getStringList("gui.queue.compass.lore"), player, waiting, region, biome, arenaName));
        DuelService service = plugin.getDuelService();
        List<String> queuedNames = service != null ? service.queuedPlayerNames() : List.of();
        String playerLine = config.getString("gui.queue.queue-player-line", "&#FF0000● &#FFFFFF{player}");
        String emptyLine = config.getString("gui.queue.queue-empty-line", "&#FF0000● &#AAAAAANo players waiting");
        if (queuedNames.isEmpty()) {
            lore.add(emptyLine);
        } else {
            for (String name : queuedNames) {
                lore.add(playerLine.replace("{player}", name));
            }
        }
        return lore;
    }

    private List<String> replaceLore(List<String> lines, Player player, int waiting,
                                     String region, String biome, String arenaName) {
        DuelService service = plugin.getDuelService();
        FileConfiguration config = plugin.getDuelConfig();
        String regionHex = config.getString("gui.queue.region-hex", "&#88CCFF");
        List<String> result = new ArrayList<>();
        if (lines == null || lines.isEmpty()) {
            return result;
        }
        for (String line : lines) {
            result.add(line
                    .replace("{waiting}", String.valueOf(waiting))
                    .replace("{position}", service != null && service.isQueued(player.getUniqueId())
                            ? String.valueOf(service.queuePosition(player.getUniqueId()))
                            : "-")
                    .replace("{region}", region)
                    .replace("{region_hex}", regionHex)
                    .replace("{ping}", String.valueOf(player.getPing()))
                    .replace("{biome}", biome)
                    .replace("{arena}", arenaName));
        }
        return result;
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
