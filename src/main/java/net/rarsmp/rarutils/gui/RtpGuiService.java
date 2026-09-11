package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpHolder;
import net.rarsmp.rarutils.rtp.RtpRegionSettings;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SkullTextures;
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
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class RtpGuiService {

    private static final Pattern LEGACY_COLOR_PATTERN = Pattern.compile("(?i)(?:&#|#)[0-9a-f]{6}|&[0-9a-fklmnorx]");
    private static final Pattern STALE_ORANGE_HEX = Pattern.compile("(?i)&#(?:FF9500|FF8C42|ffb347|FF6B22|FF8800)");

    private final RarUtils plugin;
    private final Set<UUID> mainViewers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> rtpQueueViewers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> regionsViewers = ConcurrentHashMap.newKeySet();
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
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        applyFillers(inventory, config);
        refreshMainItems(inventory, player, false);
        player.openInventory(inventory);
        mainViewers.add(player.getUniqueId());
        regionsViewers.remove(player.getUniqueId());
    }

    public void decorateMainInventory(Inventory inventory, Player viewer) {
        decorateMainInventory(inventory, viewer, false);
    }

    public void decorateRtpQueueInventory(Inventory inventory, Player viewer) {
        applyFillers(inventory, plugin.getRtpConfig());
        refreshMainItems(inventory, viewer, true);
    }

    public void decorateMainInventory(Inventory inventory, Player viewer, boolean rtpQueueMode) {
        applyFillers(inventory, plugin.getRtpConfig());
        refreshMainItems(inventory, viewer, rtpQueueMode);
    }

    public void trackRtpQueueViewer(Player player) {
        rtpQueueViewers.add(player.getUniqueId());
    }

    public void untrackRtpQueueViewer(UUID playerId) {
        rtpQueueViewers.remove(playerId);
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
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        applyCrossServerFillers(inventory, crossGui);
        populateRegionItems(inventory, player);
        placeCloseButton(inventory, crossGui);
        player.openInventory(inventory);
        mainViewers.remove(player.getUniqueId());
        regionsViewers.add(player.getUniqueId());
        prewarmFirstServerRegion(player, config);
    }

    /**
     * Kick off the destination's safe-spot search the moment the menu opens so
     * a click only has to wait out the countdown. Only one prewarm at a time —
     * ready responses carry no target, so they can't be told apart.
     */
    private void prewarmFirstServerRegion(Player player, FileConfiguration config) {
        if (plugin.getCrossServerRtpService() == null) {
            return;
        }
        ConfigurationSection regions = regionsSection(config);
        if (regions == null) {
            return;
        }
        String self = plugin.getCrossServerService() != null
                ? plugin.getCrossServerService().currentServerName()
                : null;
        for (String key : regions.getKeys(false)) {
            RtpRegionSettings region = RtpRegionSettings.fromRegionConfig(config, key);
            if (region != null && region.isServerRtp()
                    && (self == null || !self.equalsIgnoreCase(region.getCrossServerTarget()))) {
                plugin.getCrossServerRtpService().prewarm(player, region);
                return;
            }
        }
    }

    public boolean shouldOpenOverworldCrossServerGui() {
        FileConfiguration config = plugin.getRtpConfig();
        if (!config.getBoolean("cross-server.enabled", false)) {
            return false;
        }
        if (!plugin.getDatabaseService().isCrossServerEnabled()) {
            return false;
        }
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
        regionsViewers.remove(player.getUniqueId());
        navigating.remove(player.getUniqueId());
        closing.remove(player.getUniqueId());
    }

    public RtpTargetWorld typeForSlot(int slot) {
        return typeForSlot(slot, false);
    }

    public RtpTargetWorld typeForSlot(int slot, boolean rtpQueueMode) {
        FileConfiguration config = plugin.getRtpConfig();
        for (RtpTargetWorld type : RtpTargetWorld.values()) {
            if (rtpQueueMode && type == RtpTargetWorld.SPAWN) {
                continue;
            }
            String path = "gui.items." + type.configKey() + ".";
            int expectedSlot = rtpQueueMode
                    ? queueWorldSlot(type)
                    : config.getInt(path + "slot", defaultSlot(type));
            if (slot != expectedSlot) {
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

    private int queueWorldSlot(RtpTargetWorld type) {
        FileConfiguration queueConfig = plugin.getRtpQueueConfig();
        return queueConfig.getInt("gui.world-slots." + type.configKey(), defaultQueueSlot(type));
    }

    private int defaultQueueSlot(RtpTargetWorld type) {
        return switch (type) {
            case OVERWORLD -> 11;
            case NETHER -> 13;
            case END -> 15;
            case SPAWN -> -1;
        };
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

    public int mainCloseSlot() {
        FileConfiguration config = plugin.getRtpConfig();
        if (config.contains("gui.close.slot")) {
            return config.getInt("gui.close.slot", 18);
        }
        return config.getInt("gui.return.slot", 18);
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
                refreshMainItems(player.getOpenInventory().getTopInventory(), player, false);
            }
            for (UUID uuid : new HashSet<>(rtpQueueViewers)) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    rtpQueueViewers.remove(uuid);
                    continue;
                }
                if (!(player.getOpenInventory().getTopInventory().getHolder()
                        instanceof net.rarsmp.rarutils.rtpqueue.RtpQueueHolder)) {
                    rtpQueueViewers.remove(uuid);
                    continue;
                }
                if (!GuiUtil.canRefreshViewOnlyMenu(player)) {
                    continue;
                }
                refreshMainItems(player.getOpenInventory().getTopInventory(), player, true);
            }
            for (UUID uuid : new HashSet<>(regionsViewers)) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    regionsViewers.remove(uuid);
                    continue;
                }
                if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof RtpHolder holder)
                        || holder.view() != RtpHolder.View.OVERWORLD_REGIONS) {
                    regionsViewers.remove(uuid);
                    continue;
                }
                if (!GuiUtil.canRefreshViewOnlyMenu(player)) {
                    continue;
                }
                populateRegionItems(player.getOpenInventory().getTopInventory(), player);
            }
        }, interval, interval);
    }

    private void refreshMainItems(Inventory inventory, Player viewer, boolean rtpQueueMode) {
        for (RtpTargetWorld type : RtpTargetWorld.values()) {
            if (rtpQueueMode && type == RtpTargetWorld.SPAWN) {
                continue;
            }
            addWorldItem(inventory, viewer, type, rtpQueueMode);
        }
        placeMainCloseButton(inventory);
    }

    private void addWorldItem(Inventory inventory, Player viewer, RtpTargetWorld type) {
        addWorldItem(inventory, viewer, type, false);
    }

    private void addWorldItem(Inventory inventory, Player viewer, RtpTargetWorld type, boolean rtpQueueMode) {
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

        int slot = rtpQueueMode
                ? queueWorldSlot(type)
                : config.getInt(path + "slot", defaultSlot(type));
        RtpRegionSettings region = RtpRegionSettings.fromConfig(config, type);
        World world = null;
        if (region != null && region.isSpawnPointMode() && plugin.getSpawnTeleportService() != null) {
            var point = plugin.getSpawnTeleportService().getPoint(region.getSpawnPointId());
            if (point != null && point.location().getWorld() != null) {
                world = point.location().getWorld();
            }
        }
        if (world == null && region != null) {
            world = Bukkit.getWorld(region.getWorldName());
        }
        int players = world != null ? world.getPlayers().size() : 0;
        int ping = resolvePing(viewer, world);
        int radius = region != null ? region.getRadius() : 0;
        String radiusText = region != null && (region.isStaticMode() || region.isSpawnPointMode() || radius <= 0)
                ? "Fixed"
                : formatCompact(radius);

        int minRadius = config.getInt(path + "min-radius", 1000);
        int maxRadius = config.getInt(path + "max-radius", radius > 0 ? radius : 10000);
        String minRadiusText = formatCompact(minRadius);
        String maxRadiusText = region != null && (region.isStaticMode() || region.isSpawnPointMode())
                ? "Fixed"
                : formatCompact(maxRadius);

        List<String> loreLines = buildWorldLore(config, path, type, ping, players, rtpQueueMode, queueCount(type, rtpQueueMode));
        List<String> processed = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            processed.add(line
                    .replace("{players}", formatCompact(players))
                    .replace("{ping}", String.valueOf(ping))
                    .replace("{radius}", radiusText)
                    .replace("{min-radius}", minRadiusText)
                    .replace("{max-radius}", maxRadiusText));
        }
        List<Component> lore = TextUtil.parseGuiLoreList(processed);

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(worldItemName(type, config.getString(path + "name"))));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            if (material == Material.PLAYER_HEAD && meta instanceof SkullMeta skullMeta) {
                SkullTextures.apply(skullMeta, config.getString(path + "texture"));
            }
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
        String pingText = resolveRegionPing(viewer, region, world);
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
                    .replace("{ping}ms", pingText)
                    .replace("{ping}", pingText)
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
        return item;
    }

    /**
     * Real ping the viewer would have on that region: their own ping plus the
     * measured Redis round-trip to the region's server. Shows "Calculating.."
     * until the first sample exists instead of a made-up number.
     */
    private String resolveRegionPing(Player viewer, RtpRegionSettings region, World world) {
        if (region != null && region.isServerRtp()) {
            String target = region.getCrossServerTarget();
            var crossServer = plugin.getCrossServerService();
            boolean isLocal = crossServer != null && crossServer.currentServerName() != null
                    && crossServer.currentServerName().equalsIgnoreCase(target);
            if (!isLocal) {
                var pingService = plugin.getServerPingService();
                Integer rtt = pingService != null ? pingService.rtt(target) : null;
                if (rtt == null) {
                    return "Calculating..";
                }
                return (viewer.getPing() + rtt) + "ms";
            }
        }
        return resolvePing(viewer, world) + "ms";
    }

    private void placeMainCloseButton(Inventory inventory) {
        FileConfiguration config = plugin.getRtpConfig();
        ConfigurationSection section = config.getConfigurationSection("gui.close");
        if (section == null) {
            section = config.getConfigurationSection("gui.return");
        }
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", 18);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        Material material = Material.matchMaterial(section.getString("material", "GUSTER_BANNER_PATTERN"));
        if (material == null) {
            material = Material.GUSTER_BANNER_PATTERN;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&#FF0000&lCLOSE")));
            meta.lore(TextUtil.parseGuiLoreList(section.getStringList("lore")));
            item.setItemMeta(meta);
        }
        inventory.setItem(slot, item);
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
        Material material = Material.matchMaterial(config.getString("gui.fillers.material", "BLACK_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.BLACK_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(config.getString("gui.fillers.name", " ")));
            filler.setItemMeta(meta);
        }
        GuiUtil.fillAll(inventory, filler);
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
        if (crossGui != null && !crossGui.getBoolean("fillers.enabled", false)) {
            return;
        }
        if (crossGui == null) {
            GuiUtil.fillAll(inventory, fallbackFiller());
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
        GuiUtil.fillAll(inventory, filler);
    }

    private ItemStack fallbackFiller() {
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
            case NETHER -> 12;
            case END -> 13;
            case SPAWN -> 15;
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

    /**
     * Always injects the Statistics block in code so live rtp.yml copies cannot
     * leave stale Settings/PvP lore behind.
     */
    private int queueCount(RtpTargetWorld type, boolean rtpQueueMode) {
        if (!rtpQueueMode || plugin.getRtpQueueService() == null) {
            return 0;
        }
        return plugin.getRtpQueueService().countQueuedForWorld(type);
    }

    private List<String> buildWorldLore(FileConfiguration config, String path, RtpTargetWorld type,
                                        int ping, int players, boolean rtpQueueMode, int queueCount) {
        List<String> lines = normalizeConfiguredLore(config.getStringList(path + "lore"), type);
        lines.removeIf(this::isStatisticsRelatedLine);

        String accent = worldAccent(type);
        String border = config.getString(path + "statistics.border", defaultBorder(type));
        String keepInventory = config.getString(path + "statistics.keep-inventory", "Disabled");

        List<String> statistics = new ArrayList<>(List.of(
                accent + "Statistics:",
                accent + "▸ &7Border: " + accent + border,
                accent + "▸ &7Ping: " + accent + ping + "ms",
                accent + "▸ &7Players: " + accent + formatCompact(players),
                "&#FFE200▸ &7Keep Inventory: &#FFE200" + keepInventory
        ));
        if (rtpQueueMode) {
            statistics.add(accent + "▸ &7Queue: " + accent + formatCompact(queueCount));
        }

        int insertAt = findClickLineIndex(lines);
        if (insertAt < 0) {
            insertAt = lines.size();
        }
        while (insertAt > 0 && isBlankLine(lines.get(insertAt - 1))) {
            lines.remove(insertAt - 1);
            insertAt--;
        }
        lines.add(insertAt++, "&7");
        lines.addAll(insertAt, statistics);
        insertAt += statistics.size();
        while (insertAt < lines.size() && isBlankLine(lines.get(insertAt))) {
            lines.remove(insertAt);
        }
        lines.add(insertAt, "&7");
        return lines;
    }

    private boolean isStatisticsRelatedLine(String line) {
        if (line == null || line.isBlank()) {
            return false;
        }
        String plain = LEGACY_COLOR_PATTERN.matcher(line).replaceAll("").trim().toLowerCase(Locale.ROOT);
        return plain.startsWith("settings:")
                || plain.startsWith("statistics:")
                || plain.contains("pvp:")
                || plain.contains("border:")
                || plain.contains("ping:")
                || plain.contains("players:")
                || plain.contains("keep inventory:")
                || plain.contains("queue:")
                || plain.contains("type: safe zone");
    }

    private static boolean isBlankLine(String line) {
        return line == null || line.isBlank() || "&7".equals(line.trim());
    }

    private static int findClickLineIndex(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String plain = LEGACY_COLOR_PATTERN.matcher(lines.get(i)).replaceAll("").trim().toLowerCase(Locale.ROOT);
            if (plain.contains("click")) {
                return i;
            }
        }
        return -1;
    }

    private static String worldAccent(RtpTargetWorld type) {
        return switch (type) {
            case NETHER -> "&#ff0000";
            case END -> "&#ffdd44";
            case SPAWN, OVERWORLD -> "&#22ff5f";
        };
    }

    private static String worldItemName(RtpTargetWorld type, String configName) {
        return worldAccent(type) + "&l" + visibleWorldLabel(configName, type.name());
    }

    private static String visibleWorldLabel(String configName, String fallback) {
        if (configName == null || configName.isBlank()) {
            return fallback;
        }
        String plain = LEGACY_COLOR_PATTERN.matcher(configName).replaceAll("");
        plain = plain.replaceAll("(?i)&l", "").trim();
        return plain.isEmpty() ? fallback : plain.toUpperCase(Locale.ROOT);
    }

    private static List<String> normalizeConfiguredLore(List<String> lines, RtpTargetWorld type) {
        String accent = worldAccent(type);
        List<String> normalized = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (line == null) {
                normalized.add(null);
                continue;
            }
            String updated = STALE_ORANGE_HEX.matcher(line).replaceAll(accent);
            String plain = LEGACY_COLOR_PATTERN.matcher(updated).replaceAll("").trim();
            if (plain.equalsIgnoreCase("Information:")) {
                updated = accent + "Information:";
            }
            normalized.add(updated);
        }
        return normalized;
    }

    private static String defaultBorder(RtpTargetWorld type) {
        return switch (type) {
            case OVERWORLD -> "30k x 30k";
            case NETHER -> "20k x 20k";
            case END -> "15k x 15k";
            case SPAWN -> "Safe Zone";
        };
    }
}
