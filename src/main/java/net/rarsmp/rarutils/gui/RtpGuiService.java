package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpHolder;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.GuiCloseItems;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RtpGuiService {

    private final RarUtils plugin;
    private final Set<UUID> mainViewers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> navigating = ConcurrentHashMap.newKeySet();
    private final Set<UUID> closing = ConcurrentHashMap.newKeySet();
    private final Map<String, ItemStack> regionItemCache = new HashMap<>();
    private BukkitTask refreshTask;

    public RtpGuiService(RarUtils plugin) {
        this.plugin = plugin;
        startRefreshTask();
    }

    public void open(Player player) {
        openMain(player);
    }

    public void openMain(Player player) {
        FileConfiguration config = plugin.getRtpConfig();
        int size = config.getInt("gui.size", 27);
        String title = config.getString("gui.title", "&8Random Teleport");

        RtpHolder holder = new RtpHolder(RtpHolder.View.MAIN);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(title));
        holder.bind(inventory);

        applyFillers(inventory, config);
        refreshMainItems(inventory, player);
        player.openInventory(inventory);
        mainViewers.add(player.getUniqueId());
    }

    public void openOverworldRegions(Player player) {
        if (!shouldOpenOverworldCrossServerGui()) {
            openMain(player);
            return;
        }
        FileConfiguration config = plugin.getRtpConfig();
        ConfigurationSection crossGui = crossServerGuiSection(config);
        int size = crossGui != null ? crossGui.getInt("size", 27) : 27;
        String title = crossGui != null ? crossGui.getString("title", "&8Overworld — Choose Region") : "&8Overworld — Choose Region";

        RtpHolder holder = new RtpHolder(RtpHolder.View.OVERWORLD_REGIONS);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(title));
        holder.bind(inventory);

        applyCrossServerFillers(inventory, crossGui);
        populateRegionItems(inventory, player);
        placeCloseButton(inventory, crossGui);
        player.openInventory(inventory);
        mainViewers.remove(player.getUniqueId());
    }

    public boolean shouldOpenOverworldCrossServerGui() {
        FileConfiguration config = plugin.getRtpConfig();
        if (!config.getBoolean("gui.items.overworld.opens-cross-server-gui",
                config.getBoolean("gui.items.overworld.opens-sub-gui", false))) {
            return false;
        }
        ConfigurationSection regions = crossServerGuiSection(config) != null
                ? crossServerGuiSection(config).getConfigurationSection("regions")
                : null;
        return regions != null && !regions.getKeys(false).isEmpty();
    }

    /** @deprecated use {@link #shouldOpenOverworldCrossServerGui()} */
    @Deprecated
    public boolean shouldOpenOverworldSubGui() {
        return shouldOpenOverworldCrossServerGui();
    }

    public void markNavigating(Player player) {
        navigating.add(player.getUniqueId());
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId());
    }

    public void stopTracking(Player player) {
        mainViewers.remove(player.getUniqueId());
        navigating.remove(player.getUniqueId());
        closing.remove(player.getUniqueId());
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

    public String regionKeyForSlot(int slot) {
        FileConfiguration config = plugin.getRtpConfig();
        ConfigurationSection regions = regionsSection(config);
        if (regions == null) {
            return null;
        }
        for (String key : regions.getKeys(false)) {
            if (regions.getInt(key + ".slot", -1) == slot) {
                return key;
            }
        }
        return null;
    }

    public int closeButtonSlot() {
        ConfigurationSection crossGui = crossServerGuiSection(plugin.getRtpConfig());
        return crossGui != null ? crossGui.getInt("close.slot", 22) : 22;
    }

    public void markClosing(Player player) {
        closing.add(player.getUniqueId());
    }

    public boolean consumeClosing(Player player) {
        return closing.remove(player.getUniqueId());
    }

    public void invalidateRegionCache() {
        regionItemCache.clear();
    }

    public void shutdown() {
        if (refreshTask != null) {
            refreshTask.cancel();
        }
        mainViewers.clear();
        navigating.clear();
        regionItemCache.clear();
    }

    private void startRefreshTask() {
        int interval = Math.max(10, plugin.getRtpConfig().getInt("gui.live-update-interval-ticks", 10));
        refreshTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : new HashSet<>(mainViewers)) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    mainViewers.remove(uuid);
                    continue;
                }
                if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof RtpHolder holder)
                        || holder.view() != RtpHolder.View.MAIN) {
                    mainViewers.remove(uuid);
                    continue;
                }
                if (!GuiUtil.canRefreshViewOnlyMenu(player)) {
                    continue;
                }
                refreshMainItems(player.getOpenInventory().getTopInventory(), player);
            }
        }, interval, interval);
    }

    private void refreshMainItems(Inventory inventory, Player viewer) {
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
        World world = region != null ? Bukkit.getWorld(region.getWorldName()) : null;
        int players = world != null ? world.getPlayers().size() : 0;
        int ping = resolvePing(viewer, world);
        int radius = region != null ? region.getRadius() : 0;
        String radiusText = region != null && (region.isStaticMode() || radius <= 0)
                ? "Fixed"
                : formatCompact(radius);

        List<String> loreLines = config.getStringList(path + "lore");
        List<String> processed = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            processed.add(line
                    .replace("{players}", formatCompact(players))
                    .replace("{ping}", String.valueOf(ping))
                    .replace("{radius}", radiusText));
        }
        List<Component> lore = TextUtil.parseGuiLoreList(processed);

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

    private void populateRegionItems(Inventory inventory, Player viewer) {
        FileConfiguration config = plugin.getRtpConfig();
        ConfigurationSection regions = regionsSection(config);
        if (regions == null) {
            return;
        }
        for (String key : regions.getKeys(false)) {
            int slot = regions.getInt(key + ".slot", -1);
            if (slot < 0 || slot >= inventory.getSize()) {
                continue;
            }
            inventory.setItem(slot, buildRegionItem(config, key, viewer));
        }
    }

    private ItemStack buildRegionItem(FileConfiguration config, String regionKey, Player viewer) {
        ItemStack cached = regionItemCache.get(regionKey);
        if (cached != null) {
            return cached.clone();
        }

        ConfigurationSection section = regionsSection(config) != null
                ? regionsSection(config).getConfigurationSection(regionKey)
                : null;
        if (section == null) {
            return new ItemStack(Material.GRASS_BLOCK);
        }

        RtpRegionSettings region = RtpRegionSettings.fromRegionConfig(config, regionKey);
        Material material = Material.matchMaterial(section.getString("material", "GRASS_BLOCK"));
        if (material == null) {
            material = Material.GRASS_BLOCK;
        }

        World world = region != null ? Bukkit.getWorld(region.getWorldName()) : null;
        int players = world != null ? world.getPlayers().size() : 0;
        int ping = resolvePing(viewer, world);
        int radius = region != null ? region.getRadius() : section.getInt("radius", 5000);
        String radiusText = formatCompact(radius);

        List<String> loreLines = section.getStringList("lore");
        if (loreLines.isEmpty()) {
            loreLines = config.getStringList("gui.items.overworld.lore");
        }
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
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", regionKey)));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        regionItemCache.put(regionKey, item.clone());
        return item;
    }

    private void placeCloseButton(Inventory inventory, ConfigurationSection crossGui) {
        if (crossGui == null) {
            return;
        }
        ConfigurationSection close = crossGui.getConfigurationSection("close");
        int slot = close != null ? close.getInt("slot", 22) : 22;
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        ItemStack item = close != null ? GuiCloseItems.build(close) : GuiCloseItems.build(plugin);
        inventory.setItem(slot, item);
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

    private ConfigurationSection crossServerGuiSection(FileConfiguration config) {
        ConfigurationSection modern = config.getConfigurationSection("gui.items.overworld.cross-server-gui");
        if (modern != null) {
            return modern;
        }
        return config.getConfigurationSection("gui.items.overworld.sub-gui");
    }

    private ConfigurationSection regionsSection(FileConfiguration config) {
        ConfigurationSection crossGui = crossServerGuiSection(config);
        return crossGui != null ? crossGui.getConfigurationSection("regions") : null;
    }

    private void applyCrossServerFillers(Inventory inventory, ConfigurationSection crossGui) {
        if (crossGui == null || !crossGui.getBoolean("fillers.enabled", false)) {
            GuiUtil.applyOutlineFillers(inventory, outlinePane());
            return;
        }
        Material material = Material.matchMaterial(crossGui.getString("fillers.material", "BLACK_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.BLACK_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            filler.setItemMeta(meta);
        }
        GuiUtil.applyOutlineFillers(inventory, filler);
    }

    private ItemStack outlinePane() {
        ItemStack filler = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            filler.setItemMeta(meta);
        }
        return filler;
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
