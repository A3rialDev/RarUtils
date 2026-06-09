package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpHolder;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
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

public final class RtpGuiService {

    private final RarUtils plugin;
    private final Set<UUID> openViewers = ConcurrentHashMap.newKeySet();
    private BukkitTask refreshTask;

    public RtpGuiService(RarUtils plugin) {
        this.plugin = plugin;
        startRefreshTask();
    }

    public void open(Player player) {
        FileConfiguration config = plugin.getRtpConfig();
        int size = config.getInt("gui.size", 27);
        String title = config.getString("gui.title", "&8Random Teleport");

        RtpHolder holder = new RtpHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(title));
        holder.bind(inventory);

        applyFillers(inventory, config);
        refreshRegionItems(inventory, player);
        player.openInventory(inventory);
        openViewers.add(player.getUniqueId());
    }

    public void stopTracking(Player player) {
        openViewers.remove(player.getUniqueId());
    }

    public RtpTargetWorld typeForSlot(int slot) {
        FileConfiguration config = plugin.getRtpConfig();
        for (RtpTargetWorld type : RtpTargetWorld.values()) {
            String path = "gui.items." + type.configKey() + ".";
            if (slot != config.getInt(path + "slot", defaultSlot(type))) {
                continue;
            }
            String material = config.getString(path + "material", "");
            if (material != null && material.equalsIgnoreCase("AIR")) {
                return null;
            }
            return type;
        }
        return null;
    }

    public void shutdown() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        openViewers.clear();
    }

    private void startRefreshTask() {
        int interval = Math.max(5, plugin.getRtpConfig().getInt("gui.live-update-interval-ticks", 10));
        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : openViewers) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    openViewers.remove(uuid);
                    continue;
                }
                if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof RtpHolder)) {
                    openViewers.remove(uuid);
                    continue;
                }
                if (!GuiUtil.canRefreshViewOnlyMenu(player)) {
                    continue;
                }
                refreshRegionItems(player.getOpenInventory().getTopInventory(), player);
            }
        }, interval, interval);
    }

    private void refreshRegionItems(Inventory inventory, Player viewer) {
        for (RtpTargetWorld type : RtpTargetWorld.values()) {
            addWorldItem(inventory, viewer, type);
        }
    }

    private void addWorldItem(Inventory inventory, Player viewer, RtpTargetWorld type) {
        FileConfiguration config = plugin.getRtpConfig();
        String path = "gui.items." + type.configKey() + ".";
        String materialName = config.getString(path + "material");
        if (materialName == null) {
            return;
        }
        if (materialName.equalsIgnoreCase("AIR")) {
            int slot = config.getInt(path + "slot", defaultSlot(type));
            if (slot >= 0 && slot < inventory.getSize()) {
                inventory.setItem(slot, null);
            }
            return;
        }

        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            return;
        }

        int slot = config.getInt(path + "slot", defaultSlot(type));
        RtpRegionSettings region = RtpRegionSettings.fromConfig(config, type);
        World world = Bukkit.getWorld(region.getWorldName());
        int players = world != null ? world.getPlayers().size() : 0;
        int ping = resolvePing(viewer, world);
        int radius = region.getRadius();
        String radiusText = region.isStaticMode() || radius <= 0
                ? "Fixed"
                : formatCompact(radius);

        List<String> loreLines = config.getStringList(path + "lore");
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{players}", formatCompact(players))
                    .replace("{ping}", String.valueOf(ping))
                    .replace("{radius}", radiusText)));
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(config.getString(path + "name", type.prettyName())));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }

        if (slot >= 0 && slot < inventory.getSize()) {
            inventory.setItem(slot, item);
        }
    }

    private int resolvePing(Player viewer, World regionWorld) {
        int viewerPing = viewer.getPing();
        if (regionWorld != null && viewer.getWorld().equals(regionWorld)) {
            return viewerPing;
        }
        if (regionWorld != null && !regionWorld.getPlayers().isEmpty()) {
            int total = 0;
            for (Player online : regionWorld.getPlayers()) {
                total += online.getPing();
            }
            return total / regionWorld.getPlayers().size();
        }
        return viewerPing;
    }

    private void applyFillers(Inventory inventory, FileConfiguration config) {
        if (!config.getBoolean("gui.fillers.enabled", false)) {
            return;
        }
        Material material = Material.matchMaterial(config.getString("gui.fillers.material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(config.getString("gui.fillers.name", " ")));
            filler.setItemMeta(meta);
        }
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
    }

    private int defaultSlot(RtpTargetWorld type) {
        return switch (type) {
            case OVERWORLD -> 11;
            case NETHER -> 13;
            case END -> 15;
            case SPAWN -> 22;
        };
    }

    private String formatCompact(int value) {
        if (value < 1000) {
            return String.valueOf(value);
        }
        if (value < 10000) {
            double k = value / 1000.0;
            return (Math.round(k * 10.0) / 10.0) + "k";
        }
        return (value / 1000) + "k";
    }
}
