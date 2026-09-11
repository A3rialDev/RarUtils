package net.rarsmp.rarutils.shardshop;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AfkGuiService {

    private final RarUtils plugin;
    private final Set<UUID> openViewers = ConcurrentHashMap.newKeySet();
    private BukkitTask refreshTask;

    public AfkGuiService(RarUtils plugin) {
        this.plugin = plugin;
        startRefreshTask();
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        FileConfiguration config = plugin.getShardshopConfig();
        List<String> pages = config.getStringList("gui.pages");
        int totalPages = Math.max(1, pages.size());
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        String titleRaw = config.getString("gui.title", "&8Afk &7({page}/{pages})")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        AfkHolder holder = new AfkHolder(safePage);
        int size = config.getInt("gui.size", 54);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        applyFillers(inventory);
        if (!pages.isEmpty() && safePage < pages.size()) {
            putAfkPoint(inventory, pages.get(safePage));
        }
        putControls(inventory, config);
        player.openInventory(inventory);
        openViewers.add(player.getUniqueId());
    }

    public void stopTracking(Player player) {
        openViewers.remove(player.getUniqueId());
    }

    public String pointIdForPage(int page) {
        List<String> pages = plugin.getShardshopConfig().getStringList("gui.pages");
        if (page < 0 || page >= pages.size()) {
            return null;
        }
        return pages.get(page);
    }

    public int mainSlot() {
        List<Integer> slots = plugin.getShardshopConfig().getIntegerList("gui.settings-slots");
        return slots.isEmpty() ? 10 : slots.get(0);
    }

    public int controlSlot(String key, int fallback) {
        ConfigurationSection section = plugin.getShardshopConfig().getConfigurationSection("gui.controls." + key);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }

    public void shutdown() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        openViewers.clear();
    }

    private void startRefreshTask() {
        int interval = Math.max(5, plugin.getShardshopConfig().getInt("gui.live-update-interval-ticks", 10));
        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : openViewers) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    openViewers.remove(uuid);
                    continue;
                }
                if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof AfkHolder holder)) {
                    openViewers.remove(uuid);
                    continue;
                }
                if (!GuiUtil.canRefreshViewOnlyMenu(player)) {
                    continue;
                }
                refreshOpenInventory(player, holder.page());
            }
        }, interval, interval);
    }

    private void refreshOpenInventory(Player player, int page) {
        Inventory inventory = player.getOpenInventory().getTopInventory();
        String pointId = pointIdForPage(page);
        if (pointId != null) {
            putAfkPoint(inventory, pointId);
        }
    }

    private void putAfkPoint(Inventory inventory, String pointId) {
        FileConfiguration config = plugin.getShardshopConfig();
        AfkPoint point = AfkPoint.fromConfig(config, pointId);
        if (point == null) {
            return;
        }

        int players = point.arenaPlayers(plugin);
        int maxPlayers = point.maxPlayers();
        boolean full = point.isFull(plugin);
        String itemPath = full ? "points." + pointId + ".full-item" : "points." + pointId + ".enabled-item";
        ConfigurationSection section = config.getConfigurationSection(itemPath);
        if (section == null) {
            section = config.getConfigurationSection("points." + pointId + ".enabled-item");
        }
        if (section == null) {
            return;
        }

        Material material = Material.matchMaterial(section.getString("material", "AMETHYST_BLOCK"));
        if (material == null) {
            material = Material.AMETHYST_BLOCK;
        }

        List<Component> lore = new ArrayList<>();
        for (String line : section.getStringList("lore")) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{players}", String.valueOf(players))
                    .replace("{max_players}", String.valueOf(maxPlayers))));
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "Afk")));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }

        int slot = mainSlot();
        if (slot >= 0 && slot < inventory.getSize()) {
            inventory.setItem(slot, item);
        }
    }

    private void putControls(Inventory inventory, FileConfiguration config) {
        putControl(inventory, config, "previous-page");
        putControl(inventory, config, "random-spawn");
        putControl(inventory, config, "next-page");
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildItem(section));
    }

    private ItemStack buildItem(ConfigurationSection section) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", " ")));
            List<Component> lore = new ArrayList<>();
            for (String line : section.getStringList("lore")) {
                lore.add(TextUtil.parseGuiLore(line));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void applyFillers(Inventory inventory) {
        GuiUtil.applyOutlineFillers(inventory, buildItemFromParts("BLACK_STAINED_GLASS_PANE", " "));
    }

    private ItemStack buildItemFromParts(String materialName, String name) {
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.BLACK_STAINED_GLASS_PANE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            item.setItemMeta(meta);
        }
        return item;
    }
}
