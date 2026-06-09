package net.rarsmp.rarutils.crate;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ChatUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CrateSystem implements Listener, CommandExecutor, TabCompleter {

    private static final int GUI_SIZE = 27;
    private static final int SLOT_CONFIRM = 11;
    private static final int SLOT_ITEM = 13;
    private static final int SLOT_CANCEL = 15;
    private static final int HISTORY_SIZE = 54;
    private static final int[] HISTORY_SLOTS = new int[]{
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final String MSG_PREFIX = "&#E8B923&lCRATES &#888888▶ &r";

    private final RarUtils plugin;
    private final File configFile;
    private final File dataFile;
    private FileConfiguration config;
    private FileConfiguration data;

    private final Map<String, CrateDefinition> crates = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Integer>> virtualKeys = new ConcurrentHashMap<>();
    private final Map<UUID, String> pendingSet = new ConcurrentHashMap<>();
    private final Map<UUID, String> selectedCrate = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> selectedTargetByAdmin = new ConcurrentHashMap<>();
    private final Map<String, String> locationToCrate = new ConcurrentHashMap<>();
    private final Map<UUID, List<KeyGrantLog>> keyHistory = new ConcurrentHashMap<>();
    private final Map<UUID, PendingRemovalInput> pendingRemovalInputs = new ConcurrentHashMap<>();
    /** GUI layout editor: after left-clicking gray glass, empty slots receive glass without clearing the source first. */
    private final Map<UUID, Boolean> guiLayoutGlassBrush = new ConcurrentHashMap<>();

    private boolean sqlSyncEnabled = false;
    private boolean redisSyncEnabled = false;

    public CrateSystem(RarUtils plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "utils/gameplay/crates.yml");
        this.dataFile = new File(plugin.getDataFolder(), "data/crates-data.yml");
        load();
    }

    public void reload() {
        load();
    }

    public void shutdown() {
        stopRedisSubscriber();
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean hasCrate(String crateId) {
        return crateId != null && !crateId.isBlank() && crates.containsKey(normalize(crateId));
    }

    public int grantKeyAllToAllOnline(String crateId, int amount, String source, String actor) {
        return grantKeyAllLocal(crateId, amount, source, actor);
    }

    private void load() {
        loadSyncSettings();
        if (!configFile.exists()) {
            plugin.saveResource("utils/gameplay/crates.yml", false);
        }
        if (!dataFile.exists()) {
            File parent = dataFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException ignored) {
            }
        }

        this.config = YamlConfiguration.loadConfiguration(configFile);
        this.data = YamlConfiguration.loadConfiguration(dataFile);
        this.crates.clear();
        this.virtualKeys.clear();
        this.locationToCrate.clear();
        this.keyHistory.clear();
        this.pendingRemovalInputs.clear();
        this.selectedTargetByAdmin.clear();

        ConfigurationSection cratesSec = data.getConfigurationSection("crates");
        if (cratesSec != null) {
            for (String id : cratesSec.getKeys(false)) {
                ConfigurationSection sec = cratesSec.getConfigurationSection(id);
                if (sec == null) continue;
                CrateDefinition crate = CrateDefinition.fromSection(sec, id);
                crates.put(id, crate);
                if (crate.location != null) {
                    locationToCrate.put(locationKey(crate.location), id);
                }
            }
        }

        ConfigurationSection keysSec = data.getConfigurationSection("keys");
        if (keysSec != null) {
            for (String uuidRaw : keysSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidRaw);
                    ConfigurationSection per = keysSec.getConfigurationSection(uuidRaw);
                    if (per == null) continue;
                    Map<String, Integer> map = new HashMap<>();
                    for (String crateId : per.getKeys(false)) {
                        map.put(crateId.toLowerCase(Locale.ROOT), Math.max(0, per.getInt(crateId)));
                    }
                    virtualKeys.put(uuid, map);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ConfigurationSection historySec = data.getConfigurationSection("key-history");
        if (historySec != null) {
            for (String uuidRaw : historySec.getKeys(false)) {
                try {
                    UUID target = UUID.fromString(uuidRaw);
                    List<Map<?, ?>> list = historySec.getMapList(uuidRaw);
                    List<KeyGrantLog> parsed = new ArrayList<>();
                    for (Map<?, ?> raw : list) {
                        KeyGrantLog log = KeyGrantLog.fromMap(raw);
                        if (log != null) parsed.add(log);
                    }
                    parsed.sort(Comparator.comparingLong(KeyGrantLog::atMillis).reversed());
                    keyHistory.put(target, parsed);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        if (sqlSyncEnabled) {
            createCrateTablesIfNeeded();
            loadKeysFromDatabase();
            loadHistoryFromDatabase();
            startRedisSubscriber();
        } else {
            stopRedisSubscriber();
        }
    }

    private void loadSyncSettings() {
        sqlSyncEnabled = false;
        redisSyncEnabled = false;
        stopRedisSubscriber();
    }

    private synchronized void saveData() {
        data.set("crates", null);
        data.set("keys", null);
        data.set("key-history", null);
        for (Map.Entry<String, CrateDefinition> e : crates.entrySet()) {
            e.getValue().saveTo(data.createSection("crates." + e.getKey()));
        }
        for (Map.Entry<UUID, Map<String, Integer>> e : virtualKeys.entrySet()) {
            UUID uuid = e.getKey();
            for (Map.Entry<String, Integer> k : e.getValue().entrySet()) {
                data.set("keys." + uuid + "." + k.getKey(), k.getValue());
            }
        }
        for (Map.Entry<UUID, List<KeyGrantLog>> e : keyHistory.entrySet()) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (KeyGrantLog log : e.getValue()) out.add(log.serialize());
            data.set("key-history." + e.getKey(), out);
        }
        try {
            data.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save crates data: " + ex.getMessage());
        }
    }

    private void createCrateTablesIfNeeded() {
    }

    private void loadKeysFromDatabase() {
    }

    private void loadHistoryFromDatabase() {
    }

    private void loadKeysAndHistoryFor(UUID uuid) {
    }

    private void syncPlayerToDatabaseAsync(UUID uuid) {
    }

    private void syncPlayerToDatabase(UUID uuid) {
    }

    private void saveKeysToDatabase() {
    }

    private void saveHistoryToDatabase() {
    }

    private void publishRedisSync(UUID uuid) {
    }

    private void startRedisSubscriber() {
    }

    private void stopRedisSubscriber() {
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoinReloadKeys(PlayerJoinEvent event) {
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuitFlushKeys(PlayerQuitEvent event) {
    }

    private String msg(String path, String... placeholders) {
        String line = config.getString(path, "&#FF5555Missing message: " + path);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            line = line.replace("{" + placeholders[i] + "}", placeholders[i + 1]);
        }
        return TextUtil.normalizePrefix(config.getString("messages.prefix", MSG_PREFIX)) + line;
    }

    /** Single prefix + body. Use instead of {@code msg("messages.prefix") + ...} (that doubles the prefix). */
    private String prefixed(String bodyWithoutPrefix) {
        return TextUtil.normalizePrefix(config.getString("messages.prefix", MSG_PREFIX)) + bodyWithoutPrefix;
    }

    private void send(Player p, String path, String... placeholders) {
        p.sendMessage(ChatUtils.colorize(msg(path, placeholders)));
    }

    private void actionbar(Player p, String path, String... placeholders) {
        p.sendActionBar(ChatUtils.colorize(msg(path, placeholders)));
    }

    private void notifyNotEnoughKeys(Player player, CrateDefinition crate) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
        actionbar(player, "messages.not-enough-keys", "name", crate.displayName);
    }

    private String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private String locationKey(Location loc) {
        return loc.getWorld().getName() + ";" + loc.getBlockX() + ";" + loc.getBlockY() + ";" + loc.getBlockZ();
    }

    private Sound clickSound() {
        String configured = config.getString("settings.click-sound", "UI_BUTTON_CLICK");
        try {
            return Sound.valueOf(configured.toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            return Sound.UI_BUTTON_CLICK;
        }
    }

    private void playClick(Player player) {
        player.playSound(player.getLocation(), clickSound(), 0.8f, 1.2f);
    }

    private String itemName(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return "item";
        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                        .serialize(meta.displayName());
            }
        }
        return item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private ItemStack filler() {
        String materialName = config.getString("settings.gui.filler-material", "PURPLE_STAINED_GLASS_PANE");
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.PURPLE_STAINED_GLASS_PANE;
        }
        ItemStack f = new ItemStack(material);
        ItemMeta m = f.getItemMeta();
        m.displayName(TextUtil.parseGuiItemName(config.getString("settings.gui.filler-name", "&#E8B923&lCHOOSE 1 ITEM")));
        f.setItemMeta(m);
        return f;
    }

    private int getCrateGuiSize() {
        int raw = config.getInt("settings.gui.size", 27);
        if (raw < 27) raw = 27;
        if (raw > 54) raw = 54;
        raw = (raw / 9) * 9;
        if (raw < 27) raw = 27;
        return raw;
    }

    private int[] getCenterSlots(int guiSize) {
        int rows = Math.max(3, guiSize / 9);
        int centerRow = rows / 2;
        int start = centerRow * 9 + 2;
        return new int[]{start, start + 1, start + 2, start + 3, start + 4};
    }

    private List<Integer> defaultBlockedSlots(int guiSize) {
        List<Integer> out = new ArrayList<>();
        int lastRowStart = guiSize - 9;
        for (int i = 0; i < 9; i++) out.add(i);
        for (int i = lastRowStart; i < guiSize; i++) out.add(i);
        for (int row = 1; row < (guiSize / 9) - 1; row++) {
            out.add(row * 9);
            out.add(row * 9 + 8);
        }
        int[] center = getCenterSlots(guiSize);
        int leftNeighbor = center[0] - 1;
        int rightNeighbor = center[4] + 1;
        if (leftNeighbor >= 0 && leftNeighbor < guiSize) out.add(leftNeighbor);
        if (rightNeighbor >= 0 && rightNeighbor < guiSize) out.add(rightNeighbor);
        return out;
    }

    private List<Integer> getBlockedSlots(int guiSize) {
        List<Integer> raw = config.getIntegerList("settings.gui.blocked-slots");
        List<Integer> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) raw = defaultBlockedSlots(guiSize);
        for (Integer slot : raw) {
            if (slot == null) continue;
            if (slot < 0 || slot >= guiSize) continue;
            if (!out.contains(slot)) out.add(slot);
        }
        return out;
    }

    /** Slots that show gray glass — not available for rewards. */
    private Set<Integer> blockedSlotSet(int guiSize) {
        return new HashSet<>(getBlockedSlots(guiSize));
    }

    /** Empty slots in the layout (no glass pane) — rewards are configured here, left-to-right / top-to-bottom. */
    private List<Integer> getRewardSlots(int guiSize) {
        Set<Integer> blocked = blockedSlotSet(guiSize);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < guiSize; i++) {
            if (!blocked.contains(i)) out.add(i);
        }
        return out;
    }

    private boolean isRewardSlot(int slot, int guiSize) {
        return slot >= 0 && slot < guiSize && !blockedSlotSet(guiSize).contains(slot);
    }

    private void saveCratesConfig() {
        try {
            config.save(configFile);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save crates config: " + ex.getMessage());
        }
    }

    private void fillCratePattern(Inventory inv) {
        ItemStack f = filler();
        for (int slot : getBlockedSlots(inv.getSize())) {
            if (inv.getItem(slot) == null || inv.getItem(slot).getType() == Material.AIR) {
                inv.setItem(slot, f);
            }
        }
    }

    private int keyCount(UUID uuid, String crateId) {
        Map<String, Integer> m = virtualKeys.get(uuid);
        if (m == null) return 0;
        return Math.max(0, m.getOrDefault(crateId, 0));
    }

    public int getVirtualKeyCount(UUID uuid, String crateName) {
        if (uuid == null || crateName == null || crateName.isBlank()) return 0;
        return keyCount(uuid, normalize(crateName));
    }

    private void addKeys(UUID uuid, String crateId, int amount) {
        if (amount <= 0) return;
        virtualKeys.computeIfAbsent(uuid, k -> new HashMap<>());
        Map<String, Integer> map = virtualKeys.get(uuid);
        map.put(crateId, Math.max(0, map.getOrDefault(crateId, 0) + amount));
        syncPlayerToDatabaseAsync(uuid);
    }

    private boolean removeOneKey(UUID uuid, String crateId) {
        Map<String, Integer> map = virtualKeys.get(uuid);
        if (map == null) return false;
        int cur = map.getOrDefault(crateId, 0);
        if (cur <= 0) return false;
        map.put(crateId, cur - 1);
        syncPlayerToDatabaseAsync(uuid);
        return true;
    }

    private int takeKeys(UUID uuid, String crateId, int requested) {
        if (requested <= 0) return 0;
        Map<String, Integer> map = virtualKeys.get(uuid);
        if (map == null) return 0;
        int current = Math.max(0, map.getOrDefault(crateId, 0));
        int taken = Math.min(current, requested);
        map.put(crateId, current - taken);
        if (taken > 0) syncPlayerToDatabaseAsync(uuid);
        return taken;
    }

    private void logKeyGrant(UUID target, String crateId, int amount, String source, String actor) {
        if (target == null || crateId == null || crateId.isBlank() || amount <= 0) return;
        keyHistory.computeIfAbsent(target, k -> new ArrayList<>());
        List<KeyGrantLog> logs = keyHistory.get(target);
        String serverName = plugin.getDatabaseService().getServerName();
        if (serverName == null || serverName.isBlank()) {
            serverName = "Server";
        }
        logs.add(0, new KeyGrantLog(
                UUID.randomUUID().toString(),
                crateId.toLowerCase(Locale.ROOT),
                amount,
                source == null ? "UNKNOWN" : source,
                actor == null ? "SYSTEM" : actor,
                serverName,
                System.currentTimeMillis()
        ));
        if (logs.size() > 200) {
            logs.subList(200, logs.size()).clear();
        }
        syncPlayerToDatabaseAsync(target);
    }

    private String getLocalServerName() {
        String configured = plugin.getDatabaseService().getServerName();
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        return "Server";
    }

    private int grantKeyAllLocal(String crateId, int amount, String source, String actor) {
        return grantKeyAllLocal(crateId, amount, source, actor, null, null);
    }

    private int grantKeyAllLocal(String crateId, int amount, String source, String actor,
                                 String titleText, String subtitleText) {
        if (crateId == null || crateId.isBlank() || amount <= 0) return 0;
        String normalizedId = normalize(crateId);
        CrateDefinition crate = crates.get(normalizedId);
        String displayName = crate != null ? crate.displayName : normalizedId;
        boolean virtual = crate != null && crate.virtualKeyEnabled;
        int granted = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (virtual) {
                addKeys(online.getUniqueId(), normalizedId, amount);
                logKeyGrant(online.getUniqueId(), normalizedId, amount, source, actor);
            } else {
                ItemStack keyItem = crate != null && crate.virtualKeyItem != null ? crate.virtualKeyItem.clone() : new ItemStack(Material.TRIPWIRE_HOOK);
                keyItem.setAmount(amount);
                Map<Integer, ItemStack> remains = online.getInventory().addItem(keyItem);
                for (ItemStack left : remains.values()) {
                    online.getWorld().dropItemNaturally(online.getLocation(), left);
                }
            }
            online.sendMessage(ChatUtils.colorize(msg("messages.keyall-receive",
                    "amount", String.valueOf(amount),
                    "name", displayName)));
            online.playSound(online.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.3f, 1.15f);
            online.playSound(online.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.8f);
            String title = titleText != null
                    ? titleText
                    : config.getString("settings.title-keyall", "&#55FF55&lKEYALL");
            String subTitle = subtitleText != null
                    ? subtitleText
                    : config.getString("settings.subtitle-keyall", "&#AAAAAAYou have received {amount} {key}")
                        .replace("{amount}", String.valueOf(amount))
                        .replace("{key}", displayName + " key");
            online.showTitle(net.kyori.adventure.title.Title.title(
                    ChatUtils.colorize(title),
                    ChatUtils.colorize(subTitle),
                    net.kyori.adventure.title.Title.Times.times(
                            Duration.ofMillis(200),
                            Duration.ofSeconds(2),
                            Duration.ofMillis(500)
                    )
            ));
            granted++;
        }
        saveData();
        return granted;
    }

    private boolean sendProxyKeyAll(Player sender, String targetServer, String crateId, int amount,
                                    String titleText, String subtitleText) {
        if (sender == null || targetServer == null || targetServer.isBlank()) return false;
        ByteArrayDataOutput payload = ByteStreams.newDataOutput();
        payload.writeUTF(normalize(crateId));
        payload.writeInt(amount);
        payload.writeUTF(sender.getName());
        payload.writeUTF(getLocalServerName());
        payload.writeUTF(titleText == null ? "" : titleText);
        payload.writeUTF(subtitleText == null ? "" : subtitleText);
        byte[] bytes = payload.toByteArray();

        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("Forward");
        out.writeUTF(targetServer);
        out.writeUTF("coldcore:crate_keyall");
        out.writeShort(bytes.length);
        out.write(bytes);
        sender.sendPluginMessage(plugin, "BungeeCord", out.toByteArray());
        return true;
    }

    public void handleForwardedKeyAll(String crateId, int amount, String actor, String sourceServer,
                                      String titleText, String subtitleText) {
        if (crateId == null || crateId.isBlank() || amount <= 0) return;
        String src = sourceServer == null || sourceServer.isBlank() ? "KEYALL" : "KEYALL@" + sourceServer;
        grantKeyAllLocal(crateId, amount, src, actor == null || actor.isBlank() ? "SYSTEM" : actor,
                titleText == null || titleText.isBlank() ? null : titleText,
                subtitleText == null || subtitleText.isBlank() ? null : subtitleText);
    }

    private String formatAgo(long millis) {
        long diff = Math.max(0L, System.currentTimeMillis() - millis);
        long seconds = diff / 1000L;
        long minutes = seconds / 60L;
        long hours = minutes / 60L;
        long days = hours / 24L;
        if (days > 0) return days + "d ago";
        if (hours > 0) return hours + "h ago";
        if (minutes > 0) return minutes + "m ago";
        return seconds + "s ago";
    }

    private void openKeyHistoryGui(Player viewer, UUID target, String targetName, int page) {
        List<KeyGrantLog> logs = keyHistory.getOrDefault(target, Collections.emptyList());
        int maxPage = Math.max(0, (logs.size() - 1) / HISTORY_SLOTS.length);
        int safePage = Math.max(0, Math.min(page, maxPage));
        Inventory inv = Bukkit.createInventory(new KeyHistoryHolder(target, targetName, safePage), HISTORY_SIZE,
                ChatUtils.colorize("&#888888Key History: " + targetName));
        ItemStack f = filler();
        for (int i = 0; i < HISTORY_SIZE; i++) {
            boolean content = false;
            for (int s : HISTORY_SLOTS) {
                if (s == i) {
                    content = true;
                    break;
                }
            }
            if (!content) inv.setItem(i, f);
        }

        int from = safePage * HISTORY_SLOTS.length;
        int to = Math.min(logs.size(), from + HISTORY_SLOTS.length);
        int idx = 0;
        for (int i = from; i < to; i++) {
            KeyGrantLog log = logs.get(i);
            ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(ChatUtils.colorizeGuiItemName("&#55FF55" + log.crateId() + " &#AAAAAAx&#FFFFFF" + log.amount()));
            meta.lore(List.of(
                    ChatUtils.colorize("&#AAAAAASource: &#FFFFFF" + log.source()),
                    ChatUtils.colorize("&#AAAAAABy: &#FFFFFF" + log.actor()),
                    ChatUtils.colorize("&#AAAAAAServer: &#FFFFFF" + log.serverName()),
                    ChatUtils.colorize("&#AAAAAAWhen: &#FFFFFF" + formatAgo(log.atMillis())),
                    ChatUtils.colorize("&#888888ID: " + log.id()),
                    ChatUtils.colorize("&#FFFF55Click to manage keys")
            ));
            item.setItemMeta(meta);
            inv.setItem(HISTORY_SLOTS[idx++], item);
        }

        if (safePage > 0) inv.setItem(45, nav("&#FF5555Previous", Material.RED_SHULKER_BOX));
        if (safePage < maxPage) inv.setItem(53, nav("&#55FF55Next", Material.LIME_SHULKER_BOX));
        inv.setItem(49, nav("&#FF5555Close", Material.BARRIER));
        viewer.openInventory(inv);
    }

    private void openKeyHistoryDetail(Player viewer, UUID target, String targetName, int returnPage, KeyGrantLog log) {
        Inventory inv = Bukkit.createInventory(new KeyHistoryDetailHolder(target, targetName, returnPage, log), GUI_SIZE,
                ChatUtils.colorize("&#888888Manage Key Log"));
        ItemStack f = filler();
        for (int i = 0; i < GUI_SIZE; i++) inv.setItem(i, f);

        ItemStack info = new ItemStack(Material.TRIPWIRE_HOOK);
        ItemMeta meta = info.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName("&#55FF55" + log.crateId() + " &#AAAAAAx&#FFFFFF" + log.amount()));
        meta.lore(List.of(
                ChatUtils.colorize("&#AAAAAAPlayer: &#FFFFFF" + targetName),
                ChatUtils.colorize("&#AAAAAASource: &#FFFFFF" + log.source()),
                ChatUtils.colorize("&#AAAAAABy: &#FFFFFF" + log.actor()),
                ChatUtils.colorize("&#AAAAAAServer: &#FFFFFF" + log.serverName()),
                ChatUtils.colorize("&#AAAAAAWhen: &#FFFFFF" + formatAgo(log.atMillis()))
        ));
        info.setItemMeta(meta);
        inv.setItem(13, info);

        ItemStack take = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta tm = take.getItemMeta();
        tm.displayName(ChatUtils.colorizeGuiItemName("&#FF5555Take Keys"));
        tm.lore(List.of(ChatUtils.colorize("&#AAAAAAClick then type amount in chat.")));
        take.setItemMeta(tm);
        inv.setItem(11, take);
        inv.setItem(15, nav("&#AAAAAABack", Material.ARROW));
        viewer.openInventory(inv);
    }

    private ItemStack nav(String name, Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ChatUtils.colorizeGuiItemName(name));
        item.setItemMeta(meta);
        return item;
    }

    private void openCrateGui(Player player, CrateDefinition crate) {
        int size = getCrateGuiSize();
        List<Integer> rewardSlots = getRewardSlots(size);
        Inventory inv = Bukkit.createInventory(new OpenHolder(crate.id), size, ChatUtils.colorize(crate.displayName));
        fillCratePattern(inv);
        for (int i = 0; i < rewardSlots.size() && i < crate.rewards.size(); i++) {
            inv.setItem(rewardSlots.get(i), crate.rewards.get(i).clone());
        }
        player.openInventory(inv);
    }

    private void openEditGui(Player player, CrateDefinition crate) {
        int size = getCrateGuiSize();
        List<Integer> rewardSlots = getRewardSlots(size);
        Inventory inv = Bukkit.createInventory(new EditHolder(crate.id), size, ChatUtils.colorize("&#888888Edit Crate: " + crate.displayName));
        fillCratePattern(inv);
        for (int slot : rewardSlots) inv.setItem(slot, null);
        for (int i = 0; i < rewardSlots.size() && i < crate.rewards.size(); i++) {
            inv.setItem(rewardSlots.get(i), crate.rewards.get(i).clone());
        }
        player.openInventory(inv);
    }

    private void openGuiEditor(Player player) {
        int size = getCrateGuiSize();
        Inventory inv = Bukkit.createInventory(new GuiLayoutHolder(), size, ChatUtils.colorize("&#888888Crate GUI Layout Editor"));
        fillCratePattern(inv);
        player.openInventory(inv);
        player.sendMessage(ChatUtils.colorize(prefixed(
                "&#AAAAAA&#FFFFFFLeft-click gray glass &#AAAAAAto attach the brush, then &#FFFFFFleft-click empty slots &#AAAAAAto paint glass. "
                        + "&#AAAAAA&#FFFFFFRight-click glass &#AAAAAAto remove one pane. &#AAAAAA&#FFFFFFShift-click &#AAAAAAto turn the brush off. "
                        + "&#FFFFFFEmpty &#AAAAAAslots (no glass) are where crate rewards go.")));
    }

    private void openVirtualKeyEditor(Player player, CrateDefinition crate) {
        Inventory inv = Bukkit.createInventory(new VirtualKeyEditHolder(crate.id), GUI_SIZE,
                ChatUtils.colorize("&#888888Virtual Key: " + crate.displayName));
        ItemStack f = filler();
        for (int i = 0; i < GUI_SIZE; i++) inv.setItem(i, f);

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta im = info.getItemMeta();
        im.displayName(ChatUtils.colorizeGuiItemName("&#FFFF55Virtual Key Editor"));
        im.lore(List.of(
                ChatUtils.colorize("&#AAAAAADrag an item from your inventory"),
                ChatUtils.colorize("&#AAAAAAto the slot below to set the"),
                ChatUtils.colorize("&#AAAAAAvirtual key display item."),
                ChatUtils.colorize(""),
                ChatUtils.colorize("&#AAAAAACurrent: &#FFFFFF" + (crate.virtualKeyItem != null ? itemName(crate.virtualKeyItem) : "&#FF5555None")),
                ChatUtils.colorize("&#AAAAAAEnabled: " + (crate.virtualKeyEnabled ? "&#55FF55Yes" : "&#FF5555No"))
        ));
        info.setItemMeta(im);
        inv.setItem(10, info);

        ItemStack toggle = new ItemStack(crate.virtualKeyEnabled ? Material.LIME_DYE : Material.GRAY_DYE);
        ItemMeta tm = toggle.getItemMeta();
        tm.displayName(ChatUtils.colorizeGuiItemName(crate.virtualKeyEnabled ? "&#55FF55Virtual Keys: Enabled" : "&#AAAAAAVirtual Keys: Disabled"));
        tm.lore(List.of(ChatUtils.colorize("&#FFFF55Click to toggle")));
        toggle.setItemMeta(tm);
        inv.setItem(16, toggle);

        if (crate.virtualKeyItem != null) {
            inv.setItem(13, crate.virtualKeyItem.clone());
        }

        player.openInventory(inv);
    }

    private void openConfirmGui(Player player, CrateDefinition crate, ItemStack reward) {
        Inventory inv = Bukkit.createInventory(new ConfirmHolder(crate.id, reward.clone()), GUI_SIZE, ChatUtils.colorize("&#888888Confirm Purchase"));
        ItemStack f = filler();
        for (int i = 0; i < GUI_SIZE; i++) inv.setItem(i, f);

        ItemStack confirm = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
        ItemMeta cm = confirm.getItemMeta();
        cm.displayName(ChatUtils.colorizeGuiItemName("&#55FF55Confirm"));
        confirm.setItemMeta(cm);

        ItemStack cancel = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta xm = cancel.getItemMeta();
        xm.displayName(ChatUtils.colorizeGuiItemName("&#FF5555Cancel"));
        cancel.setItemMeta(xm);

        inv.setItem(SLOT_CONFIRM, confirm);
        inv.setItem(SLOT_ITEM, reward.clone());
        inv.setItem(SLOT_CANCEL, cancel);
        player.openInventory(inv);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return; // avoid off-hand duplicate triggers/messages
        Player player = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;

        String pending = pendingSet.get(player.getUniqueId());
        if (pending != null && (event.getAction() == Action.RIGHT_CLICK_BLOCK || event.getAction() == Action.LEFT_CLICK_BLOCK)) {
            CrateDefinition crate = crates.get(pending);
            if (crate != null) {
                if (crate.location != null) {
                    locationToCrate.remove(locationKey(crate.location));
                }
                crate.location = clicked.getLocation();
                locationToCrate.put(locationKey(crate.location), crate.id);
                saveData();
                send(player, "messages.set-success", "name", crate.displayName);
            }
            pendingSet.remove(player.getUniqueId());
            event.setCancelled(true);
            return;
        }

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        String crateId = locationToCrate.get(locationKey(clicked.getLocation()));
        if (crateId == null) return;
        CrateDefinition crate = crates.get(crateId);
        if (crate == null) return;
        event.setCancelled(true);
        if (crate.rewards.isEmpty()) {
            send(player, "messages.open-empty");
            return;
        }
        openCrateGui(player, crate);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Inventory top = event.getView().getTopInventory();
        if (top == null) return;
        InventoryHolder holder = top.getHolder();
        if (!(holder instanceof CrateHolder)) return;
        playClick(player);

        if (holder instanceof KeyHistoryHolder kh) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 49) {
                player.closeInventory();
                return;
            }
            if (slot == 45) {
                openKeyHistoryGui(player, kh.targetUuid(), kh.targetName(), kh.page() - 1);
                return;
            }
            if (slot == 53) {
                openKeyHistoryGui(player, kh.targetUuid(), kh.targetName(), kh.page() + 1);
                return;
            }
            for (int i = 0; i < HISTORY_SLOTS.length; i++) {
                if (slot != HISTORY_SLOTS[i]) continue;
                int index = kh.page() * HISTORY_SLOTS.length + i;
                List<KeyGrantLog> logs = keyHistory.getOrDefault(kh.targetUuid(), Collections.emptyList());
                if (index < 0 || index >= logs.size()) return;
                openKeyHistoryDetail(player, kh.targetUuid(), kh.targetName(), kh.page(), logs.get(index));
                return;
            }
            return;
        }

        if (holder instanceof KeyHistoryDetailHolder kd) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 15) {
                openKeyHistoryGui(player, kd.targetUuid(), kd.targetName(), kd.returnPage());
                return;
            }
            if (slot == 11) {
                pendingRemovalInputs.put(player.getUniqueId(),
                        new PendingRemovalInput(kd.targetUuid(), kd.targetName(), kd.returnPage(), PendingStep.CRATE_SELECTION, kd.log().crateId(), null));
                player.closeInventory();
                send(player, "messages.takeaway-prompt", "name", kd.targetName(), "crate", kd.log().crateId());
                return;
            }
            return;
        }

        if (holder instanceof OpenHolder openHolder) {
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= top.getSize()) return; // allow bottom inventory movement
            event.setCancelled(true);
            if (!isRewardSlot(slot, top.getSize())) return;
            ItemStack chosen = top.getItem(slot);
            if (chosen == null || chosen.getType() == Material.AIR) return;

            CrateDefinition crate = crates.get(openHolder.crateId);
            if (crate == null) return;

            int keys = keyCount(player.getUniqueId(), crate.id);
            if (keys < 1) {
                notifyNotEnoughKeys(player, crate);
                return;
            }
            openConfirmGui(player, crate, chosen.clone());
            return;
        }

        if (holder instanceof ConfirmHolder confirmHolder) {
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= top.getSize()) return; // allow bottom inventory movement
            event.setCancelled(true);
            CrateDefinition crate = crates.get(confirmHolder.crateId);
            if (crate == null) {
                player.closeInventory();
                return;
            }

            if (slot == SLOT_CANCEL) {
                openCrateGui(player, crate);
                return;
            }

            if (slot != SLOT_CONFIRM) return;
            if (keyCount(player.getUniqueId(), crate.id) < 1) {
                notifyNotEnoughKeys(player, crate);
                player.closeInventory();
                return;
            }
            if (!removeOneKey(player.getUniqueId(), crate.id)) {
                notifyNotEnoughKeys(player, crate);
                player.closeInventory();
                return;
            }
            saveData();
            Map<Integer, ItemStack> remains = player.getInventory().addItem(confirmHolder.reward.clone());
            if (!remains.isEmpty()) {
                for (ItemStack left : remains.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), left);
                }
            }
            send(player, "messages.purchase-success", "name", crate.displayName, "item", itemName(confirmHolder.reward));
            actionbar(player, "messages.purchase-success-actionbar", "name", crate.displayName, "item", itemName(confirmHolder.reward));
            openCrateGui(player, crate);
            return;
        }

        if (holder instanceof VirtualKeyEditHolder vkHolder) {
            int slot = event.getRawSlot();
            if (slot < 0 || slot >= top.getSize()) return; // allow bottom inventory movement
            event.setCancelled(true);
            CrateDefinition crate = crates.get(vkHolder.crateId());
            if (crate == null) return;
            if (slot == 16) {
                // Toggle virtual key
                crate.virtualKeyEnabled = !crate.virtualKeyEnabled;
                saveData();
                playClick(player);
                openVirtualKeyEditor(player, crate);
                return;
            }
            return;
        }

        if (holder instanceof GuiLayoutHolder) {
            int slot = event.getRawSlot();
            int topSize = top.getSize();
            UUID pid = player.getUniqueId();
            if (slot < 0 || slot >= topSize) {
                if (event.isShiftClick()) {
                    guiLayoutGlassBrush.remove(pid);
                    player.sendActionBar(ChatUtils.colorizeActionBar("&#AAAAAAGlass brush off."));
                }
                return;
            }
            event.setCancelled(true);
            if (event.isShiftClick()) {
                guiLayoutGlassBrush.remove(pid);
                player.sendActionBar(ChatUtils.colorizeActionBar("&#AAAAAAGlass brush off."));
                return;
            }
            ItemStack cur = top.getItem(slot);
            boolean isGlass = cur != null && cur.getType() == Material.GRAY_STAINED_GLASS_PANE;
            boolean brush = Boolean.TRUE.equals(guiLayoutGlassBrush.get(pid));
            if (isGlass) {
                if (event.isRightClick()) {
                    top.setItem(slot, null);
                    guiLayoutGlassBrush.remove(pid);
                    return;
                }
                if (!brush) {
                    guiLayoutGlassBrush.put(pid, true);
                    player.sendActionBar(ChatUtils.colorizeActionBar(
                            "&#55FF55Brush on &#888888| &#AAAAAALeft-click empty slots to add glass &#888888| &#AAAAAARight-click glass to erase &#888888| &#AAAAAAShift = off"));
                    return;
                }
                top.setItem(slot, null);
                return;
            }
            if (cur == null || cur.getType() == Material.AIR) {
                top.setItem(slot, filler());
            }
            return;
        }

        if (holder instanceof EditHolder) {
            int slot = event.getRawSlot();
            if (slot < top.getSize() && !isRewardSlot(slot, top.getSize())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (top == null) return;
        int topSize = top.getSize();
        InventoryHolder holder = top.getHolder();
        if (!(holder instanceof CrateHolder)) return;

        // EditHolder: only cancel blocked slots; allow reward slots
        if (holder instanceof EditHolder) {
            for (int slot : event.getRawSlots()) {
                if (slot < topSize && !isRewardSlot(slot, topSize)) {
                    event.setCancelled(true);
                    return;
                }
            }
            return;
        }

        // VirtualKeyEditHolder: allow slot 13 (drop zone), cancel everything else in top inventory
        if (holder instanceof VirtualKeyEditHolder) {
            for (int slot : event.getRawSlots()) {
                if (slot < topSize && slot != 13) {
                    event.setCancelled(true);
                    return;
                }
            }
            return;
        }

        // All other crate holders: cancel any drag into top inventory
        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onVirtualKeyClose(InventoryCloseEvent event) {
        Inventory inv = event.getInventory();
        if (!(inv.getHolder() instanceof VirtualKeyEditHolder vkHolder)) return;
        CrateDefinition crate = crates.get(vkHolder.crateId());
        if (crate == null) return;
        ItemStack dropped = inv.getItem(13);
        if (dropped != null && dropped.getType() != Material.AIR) {
            crate.virtualKeyItem = dropped.clone();
        }
        saveData();
        if (event.getPlayer() instanceof Player player) {
            send(player, "messages.virtualkey-saved", "name", crate.displayName);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        Inventory inv = event.getInventory();
        if (!(inv.getHolder() instanceof EditHolder editHolder)) return;
        CrateDefinition crate = crates.get(editHolder.crateId);
        if (crate == null) return;
        crate.rewards.clear();
        for (int slot : getRewardSlots(inv.getSize())) {
            ItemStack item = inv.getItem(slot);
            if (item == null || item.getType() == Material.AIR) continue;
            crate.rewards.add(item.clone());
        }
        saveData();
    }

    @EventHandler
    public void onGuiEditorClose(InventoryCloseEvent event) {
        Inventory inv = event.getInventory();
        if (!(inv.getHolder() instanceof GuiLayoutHolder)) return;
        List<Integer> blocked = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && item.getType() == Material.GRAY_STAINED_GLASS_PANE) {
                blocked.add(i);
            }
        }
        config.set("settings.gui.size", inv.getSize());
        config.set("settings.gui.blocked-slots", blocked);
        saveCratesConfig();
        if (event.getPlayer() instanceof Player player) {
            guiLayoutGlassBrush.remove(player.getUniqueId());
            player.sendMessage(ChatUtils.colorize(prefixed("&#55FF55Saved crate GUI layout.")));
        }
    }

    @EventHandler
    public void onChatInput(AsyncPlayerChatEvent event) {
        Player admin = event.getPlayer();
        PendingRemovalInput pending = pendingRemovalInputs.get(admin.getUniqueId());
        if (pending == null) return;
        event.setCancelled(true);
        String raw = event.getMessage().trim();

        if (pending.step() == PendingStep.CRATE_SELECTION) {
            List<String> selectedCrates = new ArrayList<>();
            if (raw.equalsIgnoreCase("all")) {
                Map<String, Integer> map = virtualKeys.getOrDefault(pending.targetUuid(), Collections.emptyMap());
                for (Map.Entry<String, Integer> e : map.entrySet()) {
                    if (e.getValue() > 0) selectedCrates.add(e.getKey());
                }
            } else {
                String[] tokens = raw.split("[,\\s]+");
                for (String token : tokens) {
                    if (token == null || token.isBlank()) continue;
                    String crate = normalize(token);
                    if (crates.containsKey(crate) && !selectedCrates.contains(crate)) {
                        selectedCrates.add(crate);
                    }
                }
            }
            if (selectedCrates.isEmpty()) {
                Bukkit.getScheduler().runTask(plugin, () -> send(admin, "messages.takeaway-crate-invalid"));
                return;
            }
            pendingRemovalInputs.put(admin.getUniqueId(),
                    new PendingRemovalInput(
                            pending.targetUuid(),
                            pending.targetName(),
                            pending.returnPage(),
                            PendingStep.AMOUNT_SELECTION,
                            pending.suggestedCrate(),
                            selectedCrates
                    )
            );
            Bukkit.getScheduler().runTask(plugin, () -> send(admin, "messages.takeaway-amount-prompt"));
            return;
        }

        List<String> cratesToTake = pending.selectedCrates() == null ? Collections.emptyList() : pending.selectedCrates();
        if (cratesToTake.isEmpty()) {
            pendingRemovalInputs.remove(admin.getUniqueId());
            Bukkit.getScheduler().runTask(plugin, () -> send(admin, "messages.takeaway-crate-invalid"));
            return;
        }

        int removedTotal = 0;
        String mode = raw.toLowerCase(Locale.ROOT);
        if (mode.equals("all")) {
            for (String crate : cratesToTake) {
                removedTotal += takeKeys(pending.targetUuid(), crate, Integer.MAX_VALUE);
            }
        } else {
            int amount;
            try {
                amount = Integer.parseInt(raw);
            } catch (NumberFormatException ex) {
                Bukkit.getScheduler().runTask(plugin, () -> send(admin, "messages.amount-number"));
                return;
            }
            if (amount <= 0) {
                Bukkit.getScheduler().runTask(plugin, () -> send(admin, "messages.amount-positive"));
                return;
            }
            for (String crate : cratesToTake) {
                removedTotal += takeKeys(pending.targetUuid(), crate, amount);
            }
        }

        pendingRemovalInputs.remove(admin.getUniqueId());
        saveData();
        String cratesText = String.join(", ", cratesToTake);
        final int removedFinal = removedTotal;

        Bukkit.getScheduler().runTask(plugin, () -> {
            send(admin, "messages.takeaway-success-multi",
                    "amount", String.valueOf(removedFinal),
                    "name", pending.targetName(),
                    "crates", cratesText);
            Player target = Bukkit.getPlayer(pending.targetUuid());
            if (target != null && target.isOnline()) {
                send(target, "messages.takeaway-notify-multi",
                        "amount", String.valueOf(removedFinal),
                        "crates", cratesText);
            }
            openKeyHistoryGui(admin, pending.targetUuid(), pending.targetName(), pending.returnPage());
        });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        if ("keyhistory".equalsIgnoreCase(command.getName())) {
            if (!player.hasPermission("rarutils.crates.admin")) {
                player.sendMessage(ChatUtils.permissionDenied());
                return true;
            }
            if (args.length < 1) {
                send(player, "messages.keyhistory-usage");
                return true;
            }
            Player targetOnline = Bukkit.getPlayerExact(args[0]);
            UUID targetUuid;
            String targetName;
            if (targetOnline != null) {
                targetUuid = targetOnline.getUniqueId();
                targetName = targetOnline.getName();
            } else {
                org.bukkit.OfflinePlayer off = Bukkit.getOfflinePlayer(args[0]);
                if (off.getUniqueId() == null || off.getName() == null) {
                    send(player, "messages.not-found", "name", args[0]);
                    return true;
                }
                targetUuid = off.getUniqueId();
                targetName = off.getName();
            }
            selectedTargetByAdmin.put(player.getUniqueId(), targetUuid);
            openKeyHistoryGui(player, targetUuid, targetName, 0);
            return true;
        }

        if ("keybalance".equalsIgnoreCase(command.getName())) {
            if (!player.hasPermission("rarutils.crates.admin")) {
                player.sendMessage(ChatUtils.permissionDenied());
                return true;
            }
            if (args.length < 1) {
                send(player, "messages.keybalance-usage");
                return true;
            }
            Player targetOnline = Bukkit.getPlayerExact(args[0]);
            UUID targetUuid;
            String targetName;
            if (targetOnline != null) {
                targetUuid = targetOnline.getUniqueId();
                targetName = targetOnline.getName();
            } else {
                org.bukkit.OfflinePlayer off = Bukkit.getOfflinePlayer(args[0]);
                if (off.getUniqueId() == null || off.getName() == null) {
                    send(player, "messages.not-found", "name", args[0]);
                    return true;
                }
                targetUuid = off.getUniqueId();
                targetName = off.getName();
            }
            selectedTargetByAdmin.put(player.getUniqueId(), targetUuid);
            send(player, "messages.keybalance-header", "name", targetName);
            Map<String, Integer> keyMap = virtualKeys.getOrDefault(targetUuid, Collections.emptyMap());
            if (keyMap.isEmpty()) {
                send(player, "messages.keybalance-empty", "name", targetName);
                return true;
            }
            for (Map.Entry<String, Integer> entry : keyMap.entrySet()) {
                if (entry.getValue() <= 0) continue;
                send(player, "messages.keybalance-line",
                        "crate", entry.getKey(),
                        "amount", String.valueOf(entry.getValue()));
            }
            return true;
        }

        if ("takekeys".equalsIgnoreCase(command.getName())) {
            if (!player.hasPermission("rarutils.crates.admin")) {
                player.sendMessage(ChatUtils.permissionDenied());
                return true;
            }
            if (args.length < 2) {
                send(player, "messages.takekeys-usage");
                return true;
            }
            UUID targetUuid = selectedTargetByAdmin.get(player.getUniqueId());
            if (targetUuid == null) {
                send(player, "messages.takekeys-no-target");
                return true;
            }
            String crateId = normalize(args[0]);
            if (!crates.containsKey(crateId)) {
                send(player, "messages.takekeys-crate-not-found", "crate", args[0]);
                return true;
            }
            int amount;
            try {
                amount = Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                send(player, "messages.amount-number");
                return true;
            }
            if (amount <= 0) {
                send(player, "messages.amount-positive");
                return true;
            }
            int removed = takeKeys(targetUuid, crateId, amount);
            saveData();
            org.bukkit.OfflinePlayer off = Bukkit.getOfflinePlayer(targetUuid);
            String targetName = off.getName() == null ? "Unknown" : off.getName();
            send(player, "messages.takekeys-success",
                    "amount", String.valueOf(removed),
                    "name", targetName,
                    "crate", crateId);
            Player targetOnline = Bukkit.getPlayer(targetUuid);
            if (targetOnline != null && targetOnline.isOnline()) {
                send(targetOnline, "messages.takekeys-notify",
                        "amount", String.valueOf(removed),
                        "crate", crateId);
            }
            return true;
        }

        if (!player.hasPermission("rarutils.crates.use")) {
            player.sendMessage(ChatUtils.permissionDenied());
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(ChatUtils.colorize(prefixed("&#AAAAAAUsage: /" + label + " <create|set|edit|remove|keyall|givekey|gui>")));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && args[1].equalsIgnoreCase("keys")) {
            CrateDefinition crate = crates.get(normalize(args[0]));
            if (crate == null) {
                send(player, "messages.not-found", "name", args[0]);
                return true;
            }
            int count = keyCount(player.getUniqueId(), crate.id);
            send(player, "messages.keys-count", "name", crate.displayName, "amount", String.valueOf(count));
            return true;
        }
        switch (sub) {
            case "create" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " create <name>")));
                    return true;
                }
                String rawName = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                String id = normalize(rawName);
                if (crates.containsKey(id)) {
                    send(player, "messages.exists", "name", rawName);
                    return true;
                }
                double price = Math.max(0.0, config.getDouble("settings.default-key-price", 1000.0));
                CrateDefinition crate = new CrateDefinition(id, rawName, null, price, new ArrayList<>());
                crates.put(id, crate);
                selectedCrate.put(player.getUniqueId(), id);
                saveData();
                send(player, "messages.created", "name", rawName);
                return true;
            }
            case "list" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (crates.isEmpty()) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555No crates configured.")));
                    return true;
                }
                player.sendMessage(ChatUtils.colorize(prefixed("&#55FF55Available Crates:")));
                for (CrateDefinition crate : crates.values()) {
                    player.sendMessage(ChatUtils.colorize("&#888888- &#FFFFFF" + crate.displayName + " &#AAAAAA(&#FFFF55" + crate.id + "&#AAAAAA)"));
                }
                return true;
            }
            case "set" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                String id;
                if (args.length >= 2) {
                    id = normalize(args[1]);
                } else {
                    id = selectedCrate.get(player.getUniqueId());
                }
                if (id == null || !crates.containsKey(id)) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " set <name>")));
                    return true;
                }
                pendingSet.put(player.getUniqueId(), id);
                CrateDefinition crate = crates.get(id);
                send(player, "messages.set-prompt", "name", crate.displayName);
                return true;
            }
            case "edit" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " edit <name> [virtualkey]")));
                    return true;
                }
                String id = normalize(args[1]);
                CrateDefinition crate = crates.get(id);
                if (crate == null) {
                    send(player, "messages.not-found", "name", args[1]);
                    return true;
                }
                selectedCrate.put(player.getUniqueId(), id);
                // Virtual key sub-mode
                if (args.length >= 3 && "virtualkey".equalsIgnoreCase(args[2])) {
                    if (args.length >= 4) {
                        boolean enabled = Boolean.parseBoolean(args[3]);
                        crate.virtualKeyEnabled = enabled;
                        saveData();
                        send(player, "messages.virtualkey-toggle", "name", crate.displayName, "state", enabled ? "&#55FF55enabled" : "&#FF5555disabled");
                        return true;
                    }
                    openVirtualKeyEditor(player, crate);
                    return true;
                }
                openEditGui(player, crate);
                return true;
            }
            case "remove" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " remove <name>")));
                    return true;
                }
                String id = normalize(args[1]);
                CrateDefinition removed = crates.remove(id);
                if (removed == null) {
                    send(player, "messages.not-found", "name", args[1]);
                    return true;
                }
                if (removed.location != null) {
                    locationToCrate.remove(locationKey(removed.location));
                }
                for (Map<String, Integer> m : virtualKeys.values()) {
                    m.remove(id);
                }
                saveData();
                send(player, "messages.removed", "name", removed.displayName);
                return true;
            }
            case "keyall" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (args.length < 3) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " keyall <crate|all> <amount> <server|all>")));
                    return true;
                }
                
                boolean allCrates = "all".equalsIgnoreCase(args[1]);
                Map<String, CrateDefinition> targetCrates = new HashMap<>();
                
                if (allCrates) {
                    targetCrates.putAll(crates);
                    if (targetCrates.isEmpty()) {
                        player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555No crates are configured.")));
                        return true;
                    }
                } else {
                    String id = normalize(args[1]);
                    CrateDefinition crate = crates.get(id);
                    if (crate == null) {
                        send(player, "messages.not-found", "name", args[1]);
                        return true;
                    }
                    targetCrates.put(id, crate);
                }
                int amount;
                try {
                    amount = Integer.parseInt(args[2]);
                } catch (NumberFormatException ex) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Amount must be a number.")));
                    return true;
                }
                if (amount <= 0) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Amount must be higher than 0.")));
                    return true;
                }
                String target = args.length >= 4 ? args[3] : getLocalServerName();
                String keyAllTitle = config.getString("settings.title-keyall", "&#55FF55&lKEYALL");
                String keyAllSubtitle = config.getString("settings.subtitle-keyall", "&#AAAAAAYou have received {amount} {key}")
                        .replace("{amount}", String.valueOf(amount));
                if ("all".equalsIgnoreCase(target)) {
                    int totalLocalGranted = 0;
                    for (Map.Entry<String, CrateDefinition> entry : targetCrates.entrySet()) {
                        String crateId = entry.getKey();
                        CrateDefinition crateDef = entry.getValue();
                        String title = keyAllTitle.replace("{crate}", crateDef.displayName);
                        String subtitle = keyAllSubtitle.replace("{key}", crateDef.displayName + " key");
                        int localGranted = grantKeyAllLocal(crateId, amount, "KEYALL", player.getName(), title, subtitle);
                        sendProxyKeyAll(player, "ALL", crateId, amount, title, subtitle);
                        totalLocalGranted += localGranted;
                    }
                    String crateList = allCrates ? "ALL CRATES" : targetCrates.values().iterator().next().displayName;
                    send(player, "messages.keyall-sender", "amount", String.valueOf(amount), "name", crateList);
                    player.sendMessage(ChatUtils.colorize(prefixed("&#AAAAAATarget: &#FFFFFFALL &#888888(&#FFFFFF" + totalLocalGranted + "&#AAAAAA local players&#888888)")));
                    return true;
                }

                String local = getLocalServerName();
                if (target.equalsIgnoreCase(local)) {
                    int totalLocalGranted = 0;
                    for (Map.Entry<String, CrateDefinition> entry : targetCrates.entrySet()) {
                        String crateId = entry.getKey();
                        int localGranted = grantKeyAllLocal(crateId, amount, "KEYALL", player.getName());
                        totalLocalGranted += localGranted;
                    }
                    String crateList = allCrates ? "ALL CRATES" : targetCrates.values().iterator().next().displayName;
                    send(player, "messages.keyall-sender", "amount", String.valueOf(amount), "name", crateList);
                    player.sendMessage(ChatUtils.colorize(prefixed("&#AAAAAATarget: &#FFFFFF" + local + " &#888888(&#FFFFFF" + totalLocalGranted + "&#AAAAAA players&#888888)")));
                    return true;
                }

                List<String> known = plugin.getProxyServerNames();
                boolean knownServer = known.stream().anyMatch(s -> s.equalsIgnoreCase(target));
                if (!knownServer) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Unknown server '&#FFFFFF" + target + "&#FF5555'. Use <all> or one of: &#FFFFFF" + String.join(", ", known))));
                    return true;
                }
                for (Map.Entry<String, CrateDefinition> entry : targetCrates.entrySet()) {
                    String crateId = entry.getKey();
                    CrateDefinition crateDef = entry.getValue();
                    String title = keyAllTitle.replace("{crate}", crateDef.displayName);
                    String subtitle = keyAllSubtitle.replace("{key}", crateDef.displayName + " key");
                    sendProxyKeyAll(player, target, crateId, amount, title, subtitle);
                }
                String crateList = allCrates ? "ALL CRATES" : targetCrates.values().iterator().next().displayName;
                send(player, "messages.keyall-sender", "amount", String.valueOf(amount), "name", crateList);
                player.sendMessage(ChatUtils.colorize(prefixed("&#AAAAAATarget: &#FFFFFF" + target)));
                return true;
            }
            case "givekey" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                String pfx = config.getString("messages.prefix", MSG_PREFIX);
                if (args.length < 4) {
                    player.sendMessage(ChatUtils.colorize(pfx + "&#FF5555Usage: /" + label + " givekey <player> <crate> <amount>"));
                    return true;
                }
                org.bukkit.OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                if (target == null || target.getUniqueId() == null) {
                    player.sendMessage(ChatUtils.colorize(pfx + "&#FF5555Player not found."));
                    return true;
                }
                String id = normalize(args[2]);
                CrateDefinition crate = crates.get(id);
                if (crate == null) {
                    send(player, "messages.not-found", "name", args[2]);
                    return true;
                }
                int amount;
                try {
                    amount = Integer.parseInt(args[3]);
                } catch (NumberFormatException ex) {
                    send(player, "messages.amount-number");
                    return true;
                }
                if (amount <= 0) {
                    send(player, "messages.amount-positive");
                    return true;
                }
                if (crate.virtualKeyEnabled) {
                    addKeys(target.getUniqueId(), id, amount);
                    logKeyGrant(target.getUniqueId(), id, amount, "GIVEKEY", player.getName());
                    saveData();
                } else {
                    // Give physical key items
                    Player online = Bukkit.getPlayer(target.getUniqueId());
                    if (online != null && online.isOnline()) {
                        ItemStack keyItem = crate.virtualKeyItem != null ? crate.virtualKeyItem.clone() : new ItemStack(Material.TRIPWIRE_HOOK);
                        keyItem.setAmount(amount);
                        Map<Integer, ItemStack> remains = online.getInventory().addItem(keyItem);
                        for (ItemStack left : remains.values()) {
                            online.getWorld().dropItemNaturally(online.getLocation(), left);
                        }
                    }
                }
                String targetName = target.getName() == null ? args[1] : target.getName();
                player.sendMessage(ChatUtils.colorize(pfx + "&#55FF55Gave &#FFFFFF" + amount + " &#55FF55" + crate.displayName + " key(s) to &#FFFFFF" + targetName + "&#55FF55."));
                Player online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null && online.isOnline() && !online.getUniqueId().equals(player.getUniqueId())) {
                    online.sendMessage(ChatUtils.colorize(pfx + "&#55FF55You received &#FFFFFF" + amount + " &#55FF55" + crate.displayName + " key(s)."));
                }
                return true;
            }
            case "gui" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " gui <edit|27|36|45|54>")));
                    return true;
                }
                if ("edit".equalsIgnoreCase(args[1])) {
                    openGuiEditor(player);
                    return true;
                }
                int size;
                try {
                    size = Integer.parseInt(args[1]);
                } catch (NumberFormatException ex) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Size must be 27, 36, 45, or 54.")));
                    return true;
                }
                if (size != 27 && size != 36 && size != 45 && size != 54) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Size must be 27, 36, 45, or 54.")));
                    return true;
                }
                config.set("settings.gui.size", size);
                List<Integer> current = getBlockedSlots(getCrateGuiSize());
                List<Integer> resized = new ArrayList<>();
                for (Integer s : current) {
                    if (s != null && s >= 0 && s < size) resized.add(s);
                }
                if (resized.isEmpty()) resized = defaultBlockedSlots(size);
                config.set("settings.gui.blocked-slots", resized);
                saveCratesConfig();
                player.sendMessage(ChatUtils.colorize(prefixed("&#55FF55Crate GUI size set to &#FFFFFF" + size + "&#55FF55.")));
                return true;
            }
            default -> {
                player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Unknown subcommand.")));
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) return Collections.emptyList();
        if ("keyhistory".equalsIgnoreCase(command.getName())) {
            if (!player.hasPermission("rarutils.crates.admin")) return Collections.emptyList();
            if (args.length == 1) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return partial(args[0], names);
            }
            return Collections.emptyList();
        }
        if ("keybalance".equalsIgnoreCase(command.getName())) {
            if (!player.hasPermission("rarutils.crates.admin")) return Collections.emptyList();
            if (args.length == 1) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return partial(args[0], names);
            }
            return Collections.emptyList();
        }
        if ("takekeys".equalsIgnoreCase(command.getName())) {
            if (!player.hasPermission("rarutils.crates.admin")) return Collections.emptyList();
            if (args.length == 1) {
                return partial(args[0], new ArrayList<>(crates.keySet()));
            }
            if (args.length == 2) {
                return partial(args[1], List.of("1", "2", "3", "5", "10", "25", "50", "100"));
            }
            return Collections.emptyList();
        }

        if (!player.hasPermission("rarutils.crates.use")) return Collections.emptyList();

        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("create", "set", "edit", "remove", "keyall", "givekey", "gui", "list"));
            options.addAll(crates.keySet());
            return partial(args[0], options);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gui")) {
            return partial(args[1], List.of("edit", "27", "36", "45", "54"));
        }
        if (args.length == 2 && List.of("set", "edit", "remove", "keyall", "givekey").contains(args[0].toLowerCase(Locale.ROOT))) {
            if (args[0].equalsIgnoreCase("givekey")) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return partial(args[1], names);
            }
            return partial(args[1], new ArrayList<>(crates.keySet()));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("edit")) {
            return partial(args[2], List.of("virtualkey"));
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("edit") && "virtualkey".equalsIgnoreCase(args[2])) {
            return partial(args[3], List.of("true", "false"));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("givekey")) {
            return partial(args[2], new ArrayList<>(crates.keySet()));
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("givekey")) {
            return partial(args[3], List.of("1", "2", "3", "5", "10", "25", "50", "100"));
        }
        if (args.length == 2 && crates.containsKey(args[0].toLowerCase(Locale.ROOT))) {
            return partial(args[1], List.of("keys"));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("keyall")) {
            return partial(args[2], List.of("1", "2", "3", "5", "10", "25", "50", "100"));
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("keyall")) {
            List<String> servers = new ArrayList<>();
            servers.add("all");
            servers.add(getLocalServerName());
            servers.addAll(plugin.getProxyServerNames());
            return partial(args[3], servers);
        }
        return Collections.emptyList();
    }

    private List<String> partial(String in, List<String> options) {
        String low = in.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String s : options) if (s.toLowerCase(Locale.ROOT).startsWith(low)) out.add(s);
        return out;
    }

    private interface CrateHolder extends InventoryHolder {
        @Override
        default Inventory getInventory() {
            return null;
        }
    }

    private record OpenHolder(String crateId) implements CrateHolder {}
    private record EditHolder(String crateId) implements CrateHolder {}
    private record GuiLayoutHolder() implements CrateHolder {}
    private record ConfirmHolder(String crateId, ItemStack reward) implements CrateHolder {}
    private record KeyHistoryHolder(UUID targetUuid, String targetName, int page) implements CrateHolder {}
    private record KeyHistoryDetailHolder(UUID targetUuid, String targetName, int returnPage, KeyGrantLog log) implements CrateHolder {}
    private record VirtualKeyEditHolder(String crateId) implements CrateHolder {}
    private record PendingRemovalInput(
            UUID targetUuid,
            String targetName,
            int returnPage,
            PendingStep step,
            String suggestedCrate,
            List<String> selectedCrates
    ) {}

    private enum PendingStep {
        CRATE_SELECTION,
        AMOUNT_SELECTION
    }

    private record KeyGrantLog(String id, String crateId, int amount, String source, String actor, String serverName, long atMillis) {
        private Map<String, Object> serialize() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", id);
            map.put("crate", crateId);
            map.put("amount", amount);
            map.put("source", source);
            map.put("actor", actor);
            map.put("server", serverName);
            map.put("at", atMillis);
            return map;
        }

        private static KeyGrantLog fromMap(Map<?, ?> map) {
            try {
                Object idObj = map.containsKey("id") ? map.get("id") : UUID.randomUUID().toString();
                Object crateObj = map.containsKey("crate") ? map.get("crate") : "";
                Object amountObj = map.containsKey("amount") ? map.get("amount") : 0;
                Object sourceObj = map.containsKey("source") ? map.get("source") : "UNKNOWN";
                Object actorObj = map.containsKey("actor") ? map.get("actor") : "SYSTEM";
                Object serverObj = map.containsKey("server") ? map.get("server") : "Server";
                Object atObj = map.containsKey("at") ? map.get("at") : System.currentTimeMillis();

                String id = String.valueOf(idObj);
                String crate = String.valueOf(crateObj);
                int amount = (amountObj instanceof Number n) ? n.intValue() : Integer.parseInt(String.valueOf(amountObj));
                String source = String.valueOf(sourceObj);
                String actor = String.valueOf(actorObj);
                String server = String.valueOf(serverObj);
                long at = (atObj instanceof Number n) ? n.longValue() : Long.parseLong(String.valueOf(atObj));
                if (crate.isBlank() || amount <= 0) return null;
                return new KeyGrantLog(id, crate.toLowerCase(Locale.ROOT), amount, source, actor, server, at);
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    private static final class CrateDefinition {
        private final String id;
        private String displayName;
        private Location location;
        private double keyPrice;
        private final List<ItemStack> rewards;
        private boolean virtualKeyEnabled;
        private ItemStack virtualKeyItem;

        private CrateDefinition(String id, String displayName, Location location, double keyPrice, List<ItemStack> rewards) {
            this.id = id;
            this.displayName = displayName;
            this.location = location;
            this.keyPrice = keyPrice;
            this.rewards = rewards;
            this.virtualKeyEnabled = false;
            this.virtualKeyItem = null;
        }

        private static CrateDefinition fromSection(ConfigurationSection sec, String id) {
            String display = sec.getString("display-name", id);
            double price = Math.max(0.0, sec.getDouble("key-price", 1000.0));
            Location loc = null;
            String world = sec.getString("location.world");
            if (world != null && Bukkit.getWorld(world) != null) {
                loc = new Location(
                        Bukkit.getWorld(world),
                        sec.getInt("location.x"),
                        sec.getInt("location.y"),
                        sec.getInt("location.z")
                );
            }
            List<ItemStack> rewards = new ArrayList<>();
            List<?> raw = sec.getList("rewards", Collections.emptyList());
            for (Object o : raw) {
                if (!(o instanceof Map<?, ?> map)) continue;
                try {
                    @SuppressWarnings("unchecked")
                    ItemStack item = ItemStack.deserialize((Map<String, Object>) map);
                    if (item.getType() != Material.AIR) rewards.add(item);
                } catch (Exception ignored) {
                }
            }
            CrateDefinition def = new CrateDefinition(id.toLowerCase(Locale.ROOT), display, loc, price, rewards);
            def.virtualKeyEnabled = sec.getBoolean("virtual-key.enabled", false);
            Object vkRaw = sec.get("virtual-key.item");
            if (vkRaw instanceof Map<?, ?>) {
                try {
                    @SuppressWarnings("unchecked")
                    ItemStack vk = ItemStack.deserialize((Map<String, Object>) vkRaw);
                    if (vk.getType() != Material.AIR) def.virtualKeyItem = vk;
                } catch (Exception ignored) {}
            }
            return def;
        }

        private void saveTo(ConfigurationSection sec) {
            sec.set("display-name", displayName);
            sec.set("key-price", keyPrice);
            if (location != null && location.getWorld() != null) {
                sec.set("location.world", location.getWorld().getName());
                sec.set("location.x", location.getBlockX());
                sec.set("location.y", location.getBlockY());
                sec.set("location.z", location.getBlockZ());
            }
            List<Map<String, Object>> serialized = new ArrayList<>();
            for (ItemStack reward : rewards) {
                serialized.add(reward.serialize());
            }
            sec.set("rewards", serialized);
            sec.set("virtual-key.enabled", virtualKeyEnabled);
            if (virtualKeyItem != null) {
                sec.set("virtual-key.item", virtualKeyItem.serialize());
            } else {
                sec.set("virtual-key.item", null);
            }
        }
    }
}

