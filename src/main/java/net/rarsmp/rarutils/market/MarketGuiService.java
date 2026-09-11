package net.rarsmp.rarutils.market;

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
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MarketGuiService {

    private final RarUtils plugin;
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    private BukkitTask refreshTask;

    public MarketGuiService(RarUtils plugin) {
        this.plugin = plugin;
        startRefreshTask();
    }

    public void open(Player player) {
        FileConfiguration config = plugin.getMarketConfig();
        int size = config.getInt("gui.size", 45);
        MarketHolder holder = new MarketHolder();
        Inventory inventory = Bukkit.createInventory(holder, size,
                TextUtil.parseGuiTitle(config.getString("gui.title", "&8Daily Market")));
        holder.bind(inventory);
        refresh(inventory, player);
        player.openInventory(inventory);
        viewers.add(player.getUniqueId());
    }

    public void stopTracking(Player player) {
        viewers.remove(player.getUniqueId());
    }

    public int resetClockSlot() {
        return plugin.getMarketConfig().getInt("gui.reset-clock-slot", 19);
    }

    public List<Integer> tradeSlots() {
        return plugin.getMarketConfig().getIntegerList("gui.trade-slots");
    }

    public boolean isTradeSlot(int slot) {
        return tradeSlots().contains(slot);
    }

    public void shutdown() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        viewers.clear();
    }

    private void startRefreshTask() {
        int interval = Math.max(10, plugin.getMarketConfig().getInt("gui.live-update-interval-ticks", 20));
        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : new HashSet<>(viewers)) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    viewers.remove(uuid);
                    continue;
                }
                if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof MarketHolder)) {
                    viewers.remove(uuid);
                    continue;
                }
                refresh(player.getOpenInventory().getTopInventory(), player);
            }
        }, interval, interval);
    }

    private void refresh(Inventory inventory, Player player) {
        FileConfiguration config = plugin.getMarketConfig();
        MarketService service = plugin.getMarketService();
        if (service == null) {
            return;
        }
        inventory.setItem(resetClockSlot(), resetClockItem(config, service));
        for (int slot : tradeSlots()) {
            service.catalog().tradeAt(slot).ifPresent(trade -> inventory.setItem(slot, tradeItem(trade, service, player)));
        }
    }

    private ItemStack resetClockItem(FileConfiguration config, MarketService service) {
        var section = config.getConfigurationSection("gui.reset-clock");
        Material material = Material.matchMaterial(section != null ? section.getString("material", "CLOCK") : "CLOCK");
        if (material == null) {
            material = Material.CLOCK;
        }
        String name = section != null ? section.getString("name", "&#FFAA00&lMarket Reset") : "&#FFAA00&lMarket Reset";
        List<String> lore = new ArrayList<>();
        List<String> template = section != null ? section.getStringList("lore") : List.of();
        for (String line : template) {
            lore.add(line
                    .replace("{countdown}", service.countdownText())
                    .replace("{reset-time}", service.resetTimeLabel()));
        }
        return namedItem(material, name, lore);
    }

    private ItemStack tradeItem(MarketTrade trade, MarketService service, Player player) {
        int bought = service.purchasesToday(player.getUniqueId(), trade.slot());
        List<String> lore = new ArrayList<>();
        for (String line : trade.loreTemplate()) {
            lore.add(line
                    .replace("{cost}", trade.costLabel())
                    .replace("{reward}", trade.rewardLabel())
                    .replace("{bought}", String.valueOf(bought))
                    .replace("{limit}", String.valueOf(trade.maxPerDay())));
        }
        ItemStack item = new ItemStack(trade.displayMaterial(), Math.max(1, trade.rewardAmount()));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(trade.displayName()));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler(FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of());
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
