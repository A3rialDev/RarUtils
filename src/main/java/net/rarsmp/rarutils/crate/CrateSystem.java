package net.rarsmp.rarutils.crate;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ChatUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerCommandAccess;
import java.util.function.BiConsumer;
import net.rarsmp.rarutils.util.TextUtil;
import net.rarsmp.rarutils.crate.effects.CrateEffectService;
import net.rarsmp.rarutils.crate.effects.CrateEffectsSettings;
import net.rarsmp.rarutils.crate.effects.CrateSettingsGuiService;
import net.rarsmp.rarutils.crate.effects.CrateSettingsListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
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
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CrateSystem implements Listener, CommandExecutor, TabCompleter {

    private static final int GUI_SIZE = 27;
    private static final int SLOT_CANCEL = 11;
    private static final int SLOT_ITEM = 13;
    private static final int SLOT_CONFIRM = 15;
    private static final int HISTORY_SIZE = 54;
    private static final int[] HISTORY_SLOTS = new int[]{
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final String MSG_PREFIX = "&#E8B923&lCRATES &#888888▶ &r";
    private static final String KEYALL_MSG_PREFIX = "&#FF9500&lKEYALL &#888888▶ &r";
    private static final LegacyComponentSerializer LEGACY_AMPERSAND = LegacyComponentSerializer.legacyAmpersand();

    private final RarUtils plugin;
    private final File configFile;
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
    /** GUI layout editor: pane the admin last painted with — becomes the saved filler material. */
    private final Map<UUID, Material> guiLayoutFillerMaterial = new ConcurrentHashMap<>();
    private final Map<UUID, List<PendingKeyAllNotify>> pendingKeyAllNotify = new ConcurrentHashMap<>();

    private CrateEffectService effectService;
    private CrateSettingsGuiService settingsGuiService;
    private final CrateKeyFactory keyFactory;

    private boolean sqlSyncEnabled = false;
    private boolean redisSyncEnabled = false;

    public CrateSystem(RarUtils plugin) {
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), "utils/gameplay/crates.yml");
        this.effectService = new CrateEffectService(plugin);
        this.settingsGuiService = new CrateSettingsGuiService(plugin);
        this.keyFactory = new CrateKeyFactory(plugin);
        plugin.getServer().getPluginManager().registerEvents(
                new CrateSettingsListener(plugin, settingsGuiService), plugin);
        plugin.getServer().getPluginManager().registerEvents(
                new CrateKeyProtectionListener(plugin), plugin);
        load();
        effectService.start();
    }

    public void reload() {
        if (effectService != null) {
            effectService.stop();
        }
        load();
        if (effectService != null) {
            effectService.start();
        }
    }

    public void shutdown() {
        stopRedisSubscriber();
        if (effectService != null) {
            effectService.stop();
        }
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public CrateEffectsSettings getEffects(String crateId) {
        CrateDefinition crate = crates.get(normalize(crateId));
        return crate == null ? null : crate.effects;
    }

    public void saveEffects(String crateId, CrateEffectsSettings effects) {
        CrateDefinition crate = crates.get(normalize(crateId));
        if (crate == null || effects == null) {
            return;
        }
        crate.effects = effects.copy();
        saveData();
    }

    public String displayName(String crateId) {
        CrateDefinition crate = crates.get(normalize(crateId));
        return crate == null ? crateId : crate.displayName;
    }

    public void forEachLocatedCrate(BiConsumer<Location, CrateEffectsSettings> consumer) {
        if (consumer == null) {
            return;
        }
        for (CrateDefinition crate : crates.values()) {
            if (crate.location == null || crate.location.getWorld() == null) {
                continue;
            }
            consumer.accept(crate.location, crate.effects);
        }
    }

    public void openCrateSettings(Player player, String crateId) {
        if (settingsGuiService != null) {
            settingsGuiService.open(player, normalize(crateId));
        }
    }

    public boolean hasCrate(String crateId) {
        return crateId != null && !crateId.isBlank() && crates.containsKey(normalize(crateId));
    }

    public int grantKeyAllToAllOnline(String crateId, int amount, String source, String actor) {
        return grantKeyAllOnlineOnly(crateId, amount, source, actor);
    }

    public boolean canRunScheduledKeyall() {
        String crateId = configuredKeyAllCrate();
        if (crateId.isBlank() || !hasCrate(crateId)) {
            return false;
        }
        CrateDefinition crate = crates.get(crateId);
        return crate != null && crate.isVirtualKeyEnabled();
    }

    public String configuredKeyAllCrateId() {
        return configuredKeyAllCrate();
    }

    public void recordScheduledKeyallDay() {
        data.set("scheduled-keyall.last-epoch-day", epochDay(System.currentTimeMillis()));
        saveData();
    }

    public List<String> crateIds() {
        return new ArrayList<>(crates.keySet());
    }

    public void sendKeyAllUsage(Player player) {
        send(player, "messages.keyall-usage");
    }

    public void runConfiguredKeyAll(Player actor) {
        runKeyAllWithAmount(actor, configuredKeyAllAmount());
    }

    public void runKeyAllWithAmount(Player actor, int amount) {
        String crateId = configuredKeyAllCrate();
        if (crateId.isBlank()) {
            send(actor, "messages.keyall-not-configured");
            return;
        }
        if (!hasCrate(crateId)) {
            send(actor, "messages.not-found", "name", crateId);
            return;
        }
        if (amount <= 0) {
            send(actor, "messages.amount-positive");
            return;
        }
        grantKeyAllLocal(crateId, amount, "KEYALL", actor.getName());
        CrateDefinition crate = crates.get(normalize(crateId));
        String keyName = keyDisplayName(crate);
        send(actor, "messages.keyall-sender", "amount", String.valueOf(amount), "key", keyName);
    }

    public void setKeyAllCrate(Player actor, String crateName) {
        String crateId = normalize(crateName);
        if (!hasCrate(crateId)) {
            send(actor, "messages.not-found", "name", crateName);
            return;
        }
        CrateDefinition crate = crates.get(crateId);
        config.set("keyall.crate", crateId);
        saveCratesConfig();
        send(actor, "messages.keyall-set-crate", "name", crate.displayName);
    }

    public void showKeyAllTimer(Player actor) {
        ScheduledKeyAllService timer = plugin.getScheduledKeyAllService();
        if (timer == null) {
            send(actor, "messages.keyall-timer-disabled");
            return;
        }
        if (!timer.isEnabled()) {
            send(actor, "messages.keyall-timer-disabled");
            return;
        }
        send(actor, "messages.keyall-timer-status",
                "hours", String.valueOf(configuredKeyAllIntervalHours()),
                "countdown", timer.getFormattedCountdown(),
                "crate", configuredKeyAllCrateDisplayName());
    }

    public void setKeyAllTimeHours(Player actor, String input) {
        if (input == null || input.isBlank()) {
            showKeyAllTimer(actor);
            return;
        }
        String normalized = input.toLowerCase(Locale.ROOT);
        if ("off".equals(normalized) || "disable".equals(normalized) || "false".equals(normalized)) {
            config.set("scheduled-keyall.enabled", false);
            saveCratesConfig();
            ScheduledKeyAllService timer = plugin.getScheduledKeyAllService();
            if (timer != null) {
                timer.reload();
            }
            send(actor, "messages.keyall-timer-disabled");
            return;
        }
        int hours;
        try {
            hours = Integer.parseInt(input);
        } catch (NumberFormatException ex) {
            send(actor, "messages.amount-number");
            return;
        }
        if (hours <= 0) {
            send(actor, "messages.amount-positive");
            return;
        }
        if (configuredKeyAllCrate().isBlank() || !hasCrate(configuredKeyAllCrate())) {
            send(actor, "messages.keyall-not-configured");
            return;
        }
        config.set("scheduled-keyall.enabled", true);
        config.set("scheduled-keyall.interval-hours", hours);
        config.set("scheduled-keyall.interval-minutes", hours * 60);
        saveCratesConfig();
        ScheduledKeyAllService timer = plugin.getScheduledKeyAllService();
        if (timer != null) {
            timer.reload();
        }
        send(actor, "messages.keyall-timer-set",
                "hours", String.valueOf(hours),
                "crate", configuredKeyAllCrateDisplayName());
    }

    public void setKeyAllTimer(Player actor, String input) {
        if (input == null || input.isBlank()) {
            showKeyAllTimer(actor);
            return;
        }
        String normalized = input.toLowerCase(Locale.ROOT);
        if ("off".equals(normalized) || "disable".equals(normalized) || "false".equals(normalized)) {
            config.set("scheduled-keyall.enabled", false);
            saveCratesConfig();
            ScheduledKeyAllService timer = plugin.getScheduledKeyAllService();
            if (timer != null) {
                timer.reload();
            }
            send(actor, "messages.keyall-timer-disabled");
            return;
        }
        int minutes;
        try {
            minutes = Integer.parseInt(input);
        } catch (NumberFormatException ex) {
            send(actor, "messages.amount-number");
            return;
        }
        if (minutes <= 0) {
            send(actor, "messages.amount-positive");
            return;
        }
        if (configuredKeyAllCrate().isBlank() || !hasCrate(configuredKeyAllCrate())) {
            send(actor, "messages.keyall-not-configured");
            return;
        }
        config.set("scheduled-keyall.enabled", true);
        config.set("scheduled-keyall.interval-minutes", minutes);
        int hours = (minutes + 59) / 60;
        config.set("scheduled-keyall.interval-hours", Math.max(1, hours));
        saveCratesConfig();
        ScheduledKeyAllService timer = plugin.getScheduledKeyAllService();
        if (timer != null) {
            timer.reload();
        }
        send(actor, "messages.keyall-timer-set",
                "hours", String.valueOf(Math.max(1, hours)),
                "crate", configuredKeyAllCrateDisplayName());
    }

    private int configuredKeyAllIntervalHours() {
        int hours = config.getInt("scheduled-keyall.interval-hours", -1);
        if (hours > 0) {
            return hours;
        }
        int minutes = Math.max(1, config.getInt("scheduled-keyall.interval-minutes", 60));
        return Math.max(1, (minutes + 59) / 60);
    }

    private String configuredKeyAllCrate() {
        String crate = config.getString("keyall.crate", "");
        if (crate == null || crate.isBlank()) {
            crate = config.getString("scheduled-keyall.crate", "");
        }
        return crate == null ? "" : normalize(crate);
    }

    private int configuredKeyAllAmount() {
        int amount = config.getInt("keyall.amount", -1);
        if (amount <= 0) {
            amount = config.getInt("scheduled-keyall.amount", 1);
        }
        return Math.max(1, amount);
    }

    private String configuredKeyAllCrateDisplayName() {
        String crateId = configuredKeyAllCrate();
        if (crateId.isBlank()) {
            return "None";
        }
        CrateDefinition crate = crates.get(crateId);
        return crate != null ? crate.displayName : crateId;
    }

    /**
     * Adds the starter crates once, alongside whatever already exists. Guarded by a
     * one-shot flag rather than an empty check, so deleting a template keeps it deleted
     * and servers with their own crates still get the templates added.
     */
    private void seedTemplateCratesIfEmpty(ConfigurationSection effectDefaults, ConfigurationSection keyDefaults) {
        if (data.getBoolean("templates-seeded", false)
                || !config.getBoolean("settings.seed-template-crates", true)) {
            return;
        }
        List<String> added = new ArrayList<>();
        for (CrateTemplates.Template template : CrateTemplates.all()) {
            if (crates.containsKey(template.id())) {
                continue;
            }
            CrateDefinition crate = new CrateDefinition(
                    template.id(), template.displayName(), null, template.keyPrice(),
                    new ArrayList<>(template.rewards()),
                    CrateEffectsSettings.fromSection(null, effectDefaults));
            crate.keySettings = CrateKeySettings.fromSection(null, keyDefaults);
            crate.keySettings.setMode(CrateKeySettings.Mode.VIRTUAL);
            crate.keySettings.setNameLabel(template.keyLabel());
            crate.keySettings.setNameColor(template.keyColor());
            crate.keySettings.setItemModel(template.keyModel());
            crate.keySettings.setCommand("/crates " + template.id());
            crates.put(template.id(), crate);
            added.add(template.id());
        }
        data.set("templates-seeded", true);
        saveData();
        if (added.isEmpty()) {
            plugin.getLogger().info("Template crates already present, nothing seeded.");
            return;
        }
        plugin.getLogger().info("Added template crates: " + String.join(", ", added)
                + ". Bind each to a block with /crates set <id>.");
    }

    private void load() {
        loadSyncSettings();
        if (!configFile.exists()) {
            plugin.saveResource("utils/gameplay/crates.yml", false);
        }
        this.config = YamlConfiguration.loadConfiguration(configFile);
        this.data = plugin.getYamlBlobStore().loadYaml("crates-data", "data/crates-data.yml");
        this.crates.clear();
        this.virtualKeys.clear();
        this.locationToCrate.clear();
        this.keyHistory.clear();
        this.pendingRemovalInputs.clear();
        this.selectedTargetByAdmin.clear();
        this.pendingKeyAllNotify.clear();

        ConfigurationSection effectDefaults = config.getConfigurationSection("settings.effects.defaults");
        ConfigurationSection keyDefaults = config.getConfigurationSection("settings.keys.defaults");
        ConfigurationSection cratesSec = data.getConfigurationSection("crates");
        if (cratesSec != null) {
            for (String id : cratesSec.getKeys(false)) {
                ConfigurationSection sec = cratesSec.getConfigurationSection(id);
                if (sec == null) continue;
                CrateDefinition crate = CrateDefinition.fromSection(sec, id, effectDefaults, keyDefaults);
                sanitizeCrateRewards(crate);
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

        ConfigurationSection pendingSec = data.getConfigurationSection("pending-keyall-notify");
        if (pendingSec != null) {
            for (String uuidRaw : pendingSec.getKeys(false)) {
                try {
                    UUID target = UUID.fromString(uuidRaw);
                    List<Map<?, ?>> list = pendingSec.getMapList(uuidRaw);
                    List<PendingKeyAllNotify> parsed = new ArrayList<>();
                    for (Map<?, ?> raw : list) {
                        PendingKeyAllNotify notify = PendingKeyAllNotify.fromMap(raw);
                        if (notify != null) {
                            parsed.add(notify);
                        }
                    }
                    if (!parsed.isEmpty()) {
                        pendingKeyAllNotify.put(target, parsed);
                    }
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

        // Last: seeding calls saveData(), which rewrites every section from memory.
        // Running it earlier would flush empty key balances over the stored ones.
        seedTemplateCratesIfEmpty(effectDefaults, keyDefaults);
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
        data.set("pending-keyall-notify", null);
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
        for (Map.Entry<UUID, List<PendingKeyAllNotify>> e : pendingKeyAllNotify.entrySet()) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (PendingKeyAllNotify notify : e.getValue()) {
                out.add(notify.serialize());
            }
            data.set("pending-keyall-notify." + e.getKey(), out);
        }
        plugin.getYamlBlobStore().saveYamlSync("crates-data", data);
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
        Player player = event.getPlayer();
        claimMissedScheduledKeyallOnJoin(player);
        deliverPendingKeyAllNotifications(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuitFlushKeys(PlayerQuitEvent event) {
        recordOfflineKeyallLastSeen(event.getPlayer());
        saveData();
    }

    private CrateEffectsSettings defaultEffects() {
        return CrateEffectsSettings.fromSection(null, config.getConfigurationSection("settings.effects.defaults"));
    }

    private String msg(String path, String... placeholders) {
        String line = config.getString(path, "&#FF5555Missing message: " + path);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            line = line.replace("{" + placeholders[i] + "}", placeholders[i + 1]);
        }
        return TextUtil.normalizePrefix(config.getString("messages.prefix", MSG_PREFIX)) + line;
    }

    private String keyallMsg(String path, String... placeholders) {
        String line = config.getString(path, "&#FF5555Missing message: " + path);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            line = line.replace("{" + placeholders[i] + "}", placeholders[i + 1]);
        }
        return TextUtil.normalizePrefix(config.getString("messages.keyall-prefix", KEYALL_MSG_PREFIX)) + line;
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

    private void keyallActionbar(Player p, String path, String... placeholders) {
        p.sendActionBar(ChatUtils.colorizeActionBar(keyallMsg(path, placeholders)));
    }

    private void notifyNotEnoughKeys(Player player, CrateDefinition crate) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
        send(player, "messages.not-enough-keys", "key", keyDisplayName(crate));
        player.sendActionBar(ChatUtils.colorizeActionBar(
                config.getString("messages.no-key-actionbar", "&cYou dont have this key")));
    }

    private NamespacedKey crateKeyId() {
        return new NamespacedKey(plugin, "crate_key_id");
    }

    private String keyDisplayName(CrateDefinition crate) {
        if (crate == null) {
            return "Key";
        }
        if (crate.virtualKeyItem != null && crate.virtualKeyItem.hasItemMeta()) {
            ItemMeta meta = crate.virtualKeyItem.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                return legacyColoredName(meta.displayName());
            }
        }
        return legacyColoredName(TextUtil.parse(crate.displayName).append(Component.text(" Key")));
    }

    private String legacyColoredName(Component component) {
        if (component == null) {
            return "Key";
        }
        return LEGACY_AMPERSAND.serialize(component.decoration(TextDecoration.ITALIC, false));
    }

    /**
     * A carryable key for this crate. An explicitly configured {@code virtual-key.item}
     * still wins so existing hand-built key items keep working.
     */
    private ItemStack createPhysicalKeyStack(CrateDefinition crate, int amount) {
        if (crate.virtualKeyItem != null) {
            ItemStack item = crate.virtualKeyItem.clone();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.displayName(TextUtil.parseGuiItemName("&#FFFFFF" + keyDisplayName(crate)));
                meta.getPersistentDataContainer().set(crateKeyId(), PersistentDataType.STRING, crate.id);
                item.setItemMeta(meta);
            }
            item.setAmount(Math.max(1, Math.min(64, amount)));
            return item;
        }
        return keyFactory.create(crate.id, crate.displayName, crate.keySettings, amount, false);
    }

    /** Display-only key shown in menus to represent a virtual balance. */
    private ItemStack createVirtualKeyDisplay(CrateDefinition crate, int amount) {
        return keyFactory.create(crate.id, crate.displayName, crate.keySettings, amount, true);
    }

    private boolean isPhysicalKey(ItemStack item, String crateId) {
        return keyFactory.isPhysicalKey(item, crateId);
    }

    /** Crate id a key stack belongs to, or null if the stack is not a key. */
    public String crateIdOfKey(ItemStack item) {
        return keyFactory.crateIdOf(item);
    }

    /** Action-bar text shown when a player tries to place a key as a block. */
    public String keyPlaceBlockedMessage() {
        return config.getString("messages.key-not-placeable", "&cThat is a crate key, not a block");
    }

    public CrateKeySettings.Mode keyMode(String crateId) {
        CrateDefinition crate = crates.get(crateId == null ? "" : crateId.toLowerCase(Locale.ROOT));
        return crate == null ? CrateKeySettings.Mode.VIRTUAL : crate.keySettings.getMode();
    }

    private int countPhysicalKeys(Player player, String crateId) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (isPhysicalKey(item, crateId)) {
                total += item.getAmount();
            }
        }
        ItemStack offhand = player.getInventory().getItemInOffHand();
        if (isPhysicalKey(offhand, crateId)) {
            total += offhand.getAmount();
        }
        return total;
    }

    private boolean removeOnePhysicalKey(Player player, String crateId) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!isPhysicalKey(item, crateId)) {
                continue;
            }
            if (item.getAmount() <= 1) {
                contents[slot] = null;
            } else {
                item.setAmount(item.getAmount() - 1);
            }
            player.getInventory().setStorageContents(contents);
            return true;
        }
        ItemStack offhand = player.getInventory().getItemInOffHand();
        if (isPhysicalKey(offhand, crateId)) {
            if (offhand.getAmount() <= 1) {
                player.getInventory().setItemInOffHand(null);
            } else {
                offhand.setAmount(offhand.getAmount() - 1);
            }
            return true;
        }
        return false;
    }

    private int playerKeyCount(Player player, CrateDefinition crate) {
        CrateKeySettings.Mode mode = crate.keySettings.getMode();
        int total = 0;
        if (mode.allowsVirtual()) {
            total += keyCount(player.getUniqueId(), crate.id);
        }
        if (mode.allowsPhysical()) {
            total += countPhysicalKeys(player, crate.id);
        }
        return total;
    }

    /** Physical keys are spent first so a player's stored balance is the last thing to go. */
    private boolean consumePlayerKey(Player player, CrateDefinition crate) {
        CrateKeySettings.Mode mode = crate.keySettings.getMode();
        if (mode.allowsPhysical() && removeOnePhysicalKey(player, crate.id)) {
            return true;
        }
        return mode.allowsVirtual() && removeOneKey(player.getUniqueId(), crate.id);
    }

    /** Key properties settable from chat, in the order the help menu lists them. */
    static final List<String> KEY_PROPERTIES =
            List.of("mode", "material", "name", "color", "model", "where", "command", "item");

    /** {@code /crates key <crate> <property> [value]} — the single place key settings are edited. */
    private boolean handleKeyCommand(Player player, String label, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatUtils.colorize(prefixed(
                    "&#FF5555Usage: &#FFFFFF/" + label + " key <crate> <" + String.join("|", KEY_PROPERTIES) + "> [value]")));
            return true;
        }
        String id = normalize(args[1]);
        CrateDefinition crate = crates.get(id);
        if (crate == null) {
            send(player, "messages.not-found", "name", args[1]);
            return true;
        }
        CrateKeySettings key = crate.keySettings;

        if (args.length == 2) {
            sendKeySummary(player, label, id, crate);
            return true;
        }

        String property = args[2].toLowerCase(Locale.ROOT);
        if ("item".equals(property)) {
            openVirtualKeyEditor(player, crate);
            return true;
        }
        if (args.length < 4) {
            player.sendMessage(ChatUtils.colorize(prefixed(
                    "&#FF5555Usage: &#FFFFFF/" + label + " key " + id + " " + property + " <value>")));
            return true;
        }
        String value = String.join(" ", Arrays.copyOfRange(args, 3, args.length)).trim();

        String applied;
        switch (property) {
            case "mode" -> {
                CrateKeySettings.Mode parsed = CrateKeySettings.Mode.parse(value, null);
                if (parsed == null) {
                    player.sendMessage(ChatUtils.colorize(prefixed(
                            "&#FF5555Mode must be &#FFFFFFvirtual&#FF5555, &#FFFFFFphysical &#FF5555or &#FFFFFFboth&#FF5555.")));
                    return true;
                }
                key.setMode(parsed);
                applied = parsed.name();
            }
            case "material" -> {
                Material material = Material.matchMaterial(value.toUpperCase(Locale.ROOT));
                if (material == null || !material.isItem() || material.isAir()) {
                    player.sendMessage(ChatUtils.colorize(prefixed(
                            "&#FF5555Unknown item material: &#FFFFFF" + value)));
                    return true;
                }
                key.setMaterial(material);
                applied = material.name();
            }
            case "name" -> {
                key.setNameLabel(value);
                applied = value;
            }
            case "color" -> {
                key.setNameColor(value);
                applied = key.getNameColor();
                if (!applied.equalsIgnoreCase(normalizeHexInput(value))) {
                    player.sendMessage(ChatUtils.colorize(prefixed(
                            "&#FF5555Not a hex colour, kept &#FFFFFF" + applied + "&#FF5555. Use #RRGGBB.")));
                    return true;
                }
            }
            case "model" -> {
                key.setItemModel("none".equalsIgnoreCase(value) ? "" : value);
                applied = key.getItemModel().isEmpty() ? "none (vanilla texture)" : key.getItemModel();
            }
            case "where" -> {
                key.setWhereToUse(value);
                applied = value;
            }
            case "command" -> {
                key.setCommand(value);
                applied = value;
            }
            default -> {
                player.sendMessage(ChatUtils.colorize(prefixed(
                        "&#FF5555Unknown property &#FFFFFF" + property + "&#FF5555. One of: &#FFFFFF"
                                + String.join(", ", KEY_PROPERTIES))));
                return true;
            }
        }

        saveData();
        playClick(player);
        player.sendMessage(ChatUtils.colorize(prefixed(
                "&#55FF55Set &#FFFFFF" + property + " &#55FF55to &#FFFFFF" + applied
                        + " &#55FF55for &#FFFFFF" + crate.displayName + "&#55FF55.")));
        return true;
    }

    private static String normalizeHexInput(String input) {
        if (input == null) {
            return "";
        }
        String hex = input.replace("&#", "").replace("#", "").trim();
        return hex.length() == 6 ? "#" + hex.toUpperCase(Locale.ROOT) : "";
    }

    private void sendKeySummary(Player player, String label, String id, CrateDefinition crate) {
        CrateKeySettings key = crate.keySettings;
        player.sendMessage(ChatUtils.colorize(prefixed("&#E8B923Key settings for &#FFFFFF" + crate.displayName)));
        player.sendMessage(ChatUtils.colorize("  &#888888mode     &#FFFFFF" + key.getMode().name()));
        player.sendMessage(ChatUtils.colorize("  &#888888material &#FFFFFF" + key.getMaterial().name()));
        player.sendMessage(ChatUtils.colorize("  &#888888name     " + key.styledName()));
        player.sendMessage(ChatUtils.colorize("  &#888888color    &#FFFFFF" + key.getNameColor()));
        player.sendMessage(ChatUtils.colorize("  &#888888model    &#FFFFFF"
                + (key.getItemModel().isEmpty() ? "none" : key.getItemModel())));
        player.sendMessage(ChatUtils.colorize("  &#888888where    &#FFFFFF" + key.getWhereToUse()));
        player.sendMessage(ChatUtils.colorize("  &#888888command  &#FFFFFF" + key.getCommand()));
        player.sendMessage(ChatUtils.colorize("&#888888Change with &#FFFFFF/" + label + " key " + id + " <property> <value>"));
    }

    private void sendCrateHelp(Player player, String label) {
        boolean admin = player.hasPermission("rarutils.crates.admin");
        player.sendMessage(ChatUtils.colorize(prefixed("&#E8B923Crate commands")));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " &#888888- open the crate menu"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " list &#888888- every crate and its key count"));
        if (!admin) {
            return;
        }
        player.sendMessage(ChatUtils.colorize("&#888888Setup:"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " create <id> &#888888- new crate"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " remove <id> &#888888- delete a crate"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " set <id> &#888888- bind it to a block"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " edit <id> &#888888- reward editor"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " settings <id> &#888888- animations and aura"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " gui &#888888- GUI layout editor"));
        player.sendMessage(ChatUtils.colorize("&#888888Keys:"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " key <id> &#888888- show key settings"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " key <id> mode <virtual|physical|both>"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " key <id> material|name|color|model|where|command <value>"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " givekey <player> <id> <amount>"));
        player.sendMessage(ChatUtils.colorize("  &#FFFFFF/" + label + " keyall [amount] &#888888- grant to everyone"));
        player.sendMessage(ChatUtils.colorize("&#888888Also: &#FFFFFF/keybalance &#888888and &#FFFFFF/keyhistory &#888888per player"));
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

    private Sound rewardSound() {
        String configured = config.getString("settings.reward-sound", "ENTITY_PLAYER_LEVELUP");
        try {
            return Sound.valueOf(configured.toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            return Sound.ENTITY_PLAYER_LEVELUP;
        }
    }

    private void playRewardSound(Player player) {
        player.playSound(player.getLocation(), rewardSound(), 1.0f, 1.0f);
    }

    private String coloredCrateName(CrateDefinition crate) {
        String accent = config.getString("accent", "&#E8B923");
        String plain = TextUtil.stripLegacyColors(crate.displayName);
        if (plain == null || plain.isBlank()) {
            plain = crate.id;
        }
        return accent + plain;
    }

    private void notifyRewardReceived(Player player, CrateDefinition crate, ItemStack reward) {
        send(player, "messages.reward-received", "crate", coloredCrateName(crate));
        playRewardSound(player);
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

    private ItemStack crateGlassFiller() {
        Material material = getFillerMaterial();
        ItemStack f = new ItemStack(material);
        ItemMeta m = f.getItemMeta();
        if (m != null) {
            m.displayName(buildCrateFillerName());
            List<String> loreLines = config.getStringList("settings.gui.filler-lore");
            if (!loreLines.isEmpty()) {
                List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
                for (String line : loreLines) {
                    lore.add(TextUtil.parse(line));
                }
                m.lore(lore);
            }
            f.setItemMeta(m);
        }
        return f;
    }

    /**
     * Filler item for the layout editor. Uses whichever pane the admin last placed so the
     * chosen glass colour survives instead of snapping back to the configured material.
     */
    private ItemStack layoutFiller(UUID editor) {
        Material chosen = guiLayoutFillerMaterial.get(editor);
        if (chosen == null || chosen == getFillerMaterial()) {
            return crateGlassFiller();
        }
        ItemStack item = crateGlassFiller();
        item.setType(chosen);
        return item;
    }

    private ItemStack blankGlassFiller() {
        ItemStack f = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta m = f.getItemMeta();
        if (m != null) {
            m.displayName(net.kyori.adventure.text.Component.space());
            f.setItemMeta(m);
        }
        return f;
    }

    private Material getFillerMaterial() {
        String materialName = config.getString("settings.gui.filler-material", "GRAY_STAINED_GLASS_PANE");
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return material;
    }

    private net.kyori.adventure.text.Component buildCrateFillerName() {
        String label = config.getString("settings.gui.filler-name", "choose 1 item");
        String color = config.getString("settings.gui.filler-color", "&7");
        String plain = label.replaceAll("(?i)(?:&#|#)[0-9a-f]{6}|&[0-9a-fklmnorx]", "").trim();
        if (plain.isEmpty()) {
            plain = "choose 1 item";
        }
        if (!label.equals(plain)) {
            return TextUtil.parse(label);
        }
        return TextUtil.parse(color + TextUtil.toTinyCaps(plain.toLowerCase(Locale.ROOT)));
    }

    private void sanitizeCrateRewards(CrateDefinition crate) {
        if (crate == null || plugin.getItemWorthService() == null) {
            return;
        }
        for (int i = 0; i < crate.rewards.size(); i++) {
            ItemStack reward = crate.rewards.get(i);
            ItemStack cleaned = prepareCrateReward(reward);
            crate.rewards.set(i, cleaned);
        }
    }

    private ItemStack prepareCrateReward(ItemStack item) {
        if (item == null) {
            return null;
        }
        ItemStack clone = item.clone();
        if (plugin.getItemWorthService() != null) {
            plugin.getItemWorthService().stripWorth(clone);
        }
        return clone;
    }

    private ItemStack filler() {
        return crateGlassFiller();
    }

    private int getCrateGuiSize() {
        int raw = config.getInt("settings.gui.size", 36);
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

    /** Reward slots from config, or all non-blocked slots as fallback. */
    private List<Integer> getRewardSlots(int guiSize) {
        List<Integer> configured = config.getIntegerList("settings.gui.reward-slots");
        if (configured != null && !configured.isEmpty()) {
            List<Integer> out = new ArrayList<>();
            for (Integer slot : configured) {
                if (slot != null && slot >= 0 && slot < guiSize) {
                    out.add(slot);
                }
            }
            if (!out.isEmpty()) {
                return out;
            }
        }
        Set<Integer> blocked = blockedSlotSet(guiSize);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < guiSize; i++) {
            if (!blocked.contains(i)) out.add(i);
        }
        return out;
    }

    private boolean isRewardSlot(int slot, int guiSize) {
        return slot >= 0 && slot < guiSize && getRewardSlots(guiSize).contains(slot);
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
        Set<Integer> rewardSlots = new HashSet<>(getRewardSlots(inv.getSize()));
        for (int i = 0; i < inv.getSize(); i++) {
            if (rewardSlots.contains(i)) {
                continue;
            }
            inv.setItem(i, f);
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

    public int getPlayerKeyCount(Player player, String crateName) {
        if (player == null || crateName == null || crateName.isBlank()) {
            return 0;
        }
        CrateDefinition crate = crates.get(normalize(crateName));
        if (crate == null) {
            return 0;
        }
        return playerKeyCount(player, crate);
    }

    public String getKeyDisplayName(String crateName) {
        CrateDefinition crate = crates.get(normalize(crateName));
        return keyDisplayName(crate);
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

    private int grantKeyAllToEveryone(String crateId, int amount, String source, String actor) {
        return grantKeyAllOnlineOnly(crateId, amount, source, actor);
    }

    private int grantKeyAllOnlineOnly(String crateId, int amount, String source, String actor) {
        if (crateId == null || crateId.isBlank() || amount <= 0) {
            return 0;
        }
        String normalizedId = normalize(crateId);
        CrateDefinition crate = crates.get(normalizedId);
        String keyName = keyDisplayName(crate);
        boolean virtual = crate == null || crate.isVirtualKeyEnabled();

        int granted = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            grantKeyAllToPlayer(online, normalizedId, crate, amount, source, actor, virtual, keyName);
            granted++;
        }
        saveData();
        return granted;
    }

    private boolean offlineKeyAllEnabled() {
        return config.getBoolean("offline-keyall.enabled", true);
    }

    private int offlineKeysPerDay() {
        return Math.max(1, config.getInt("offline-keyall.keys-per-day", 1));
    }

    private static long epochDay(long millis) {
        return millis / 86_400_000L;
    }

    private String offlineDailyPath(UUID uuid) {
        return "offline-daily-keyall." + uuid;
    }

    private void recordOfflineKeyallLastSeen(Player player) {
        if (player == null) {
            return;
        }
        data.set(offlineDailyPath(player.getUniqueId()) + ".last-seen-ms", System.currentTimeMillis());
    }

    private void claimMissedScheduledKeyallOnJoin(Player player) {
        if (!offlineKeyAllEnabled()) {
            return;
        }
        String crateId = configuredKeyAllCrate();
        if (crateId.isBlank() || !hasCrate(crateId)) {
            return;
        }
        String normalizedId = normalize(crateId);
        CrateDefinition crate = crates.get(normalizedId);
        if (crate == null || !crate.isVirtualKeyEnabled()) {
            return;
        }

        long todayDay = epochDay(System.currentTimeMillis());
        long lastScheduledDay = data.getLong("scheduled-keyall.last-epoch-day", -1L);
        if (lastScheduledDay != todayDay) {
            return;
        }

        UUID uuid = player.getUniqueId();
        String path = offlineDailyPath(uuid);
        if (data.getLong(path + ".scheduled-receive-day", -1L) == todayDay) {
            return;
        }
        if (data.getLong(path + ".last-grant-epoch-day", -1L) == todayDay) {
            return;
        }

        int keys = offlineKeysPerDay();
        addKeys(uuid, normalizedId, keys);
        logKeyGrant(uuid, normalizedId, keys, "SCHEDULED_KEYALL_JOIN", "SYSTEM");
        data.set(path + ".last-grant-epoch-day", todayDay);
        saveData();
        notifyKeyAllReceived(player, keys, keyDisplayName(crate));
    }

    private void grantKeyAllToPlayer(Player player, String crateId, CrateDefinition crate, int amount,
                                     String source, String actor, boolean virtual, String keyName) {
        if (virtual) {
            addKeys(player.getUniqueId(), crateId, amount);
            logKeyGrant(player.getUniqueId(), crateId, amount, source, actor);
        } else {
            givePhysicalKeys(player, crate, amount);
            logKeyGrant(player.getUniqueId(), crateId, amount, source, actor);
        }
        if ("SCHEDULED_KEYALL".equals(source)) {
            long todayDay = epochDay(System.currentTimeMillis());
            String path = offlineDailyPath(player.getUniqueId());
            data.set(path + ".scheduled-receive-day", todayDay);
            data.set(path + ".last-grant-epoch-day", todayDay);
        }
        notifyKeyAllReceived(player, amount, keyName);
    }

    private void givePhysicalKeys(Player player, CrateDefinition crate, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            int stackSize = Math.min(64, remaining);
            ItemStack keyItem = createPhysicalKeyStack(crate, stackSize);
            Map<Integer, ItemStack> remains = player.getInventory().addItem(keyItem);
            for (ItemStack left : remains.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), left);
            }
            remaining -= stackSize;
        }
    }

    private void notifyKeyAllReceived(Player player, int amount, String keyName) {
        notifyKeyReceived(player, amount, keyName, "messages.keyall-actionbar", "messages.key-received", true);
    }

    private void notifyKeyReceived(Player player, int amount, String keyName,
                                     String actionBarPath, String chatPath, boolean keyallPrefix) {
        if (keyallPrefix) {
            keyallActionbar(player, actionBarPath,
                    "amount", String.valueOf(amount),
                    "key", keyName);
            player.sendMessage(ChatUtils.colorize(keyallMsg(chatPath,
                    "amount", String.valueOf(amount),
                    "key", keyName)));
        } else {
            actionbar(player, actionBarPath,
                    "amount", String.valueOf(amount),
                    "key", keyName);
            player.sendMessage(ChatUtils.colorize(msg(chatPath,
                    "amount", String.valueOf(amount),
                    "key", keyName)));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
    }

    private void queueKeyAllNotification(UUID uuid, String crateId, int amount, String keyName, boolean physical) {
        pendingKeyAllNotify.computeIfAbsent(uuid, ignored -> new ArrayList<>())
                .add(new PendingKeyAllNotify(crateId, amount, keyName, physical));
    }

    private void deliverPendingKeyAllNotifications(Player player) {
        List<PendingKeyAllNotify> pending = pendingKeyAllNotify.remove(player.getUniqueId());
        if (pending == null || pending.isEmpty()) {
            return;
        }
        saveData();
        for (int i = 0; i < pending.size(); i++) {
            PendingKeyAllNotify notify = pending.get(i);
            long delayTicks = 40L + (i * 50L);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (notify.physical()) {
                    CrateDefinition crate = crates.get(notify.crateId());
                    givePhysicalKeys(player, crate, notify.amount());
                }
                notifyKeyAllReceived(player, notify.amount(), notify.keyName());
            }, delayTicks);
        }
    }

    private int grantKeyAllLocal(String crateId, int amount, String source, String actor) {
        return grantKeyAllToEveryone(crateId, amount, source, actor);
    }

    private boolean sendProxyKeyAll(Player sender, String targetServer, String crateId, int amount) {
        if (sender == null || targetServer == null || targetServer.isBlank()) return false;
        ByteArrayDataOutput payload = ByteStreams.newDataOutput();
        payload.writeUTF(normalize(crateId));
        payload.writeInt(amount);
        payload.writeUTF(sender.getName());
        payload.writeUTF(getLocalServerName());
        payload.writeUTF("");
        payload.writeUTF("");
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

    private void dispatchKeyAllToNetwork(Player sender, String targetServer, String crateId, int amount) {
        if (targetServer == null || targetServer.isBlank()) {
            grantKeyAllLocal(crateId, amount, "KEYALL", sender.getName());
            return;
        }
        if ("all".equalsIgnoreCase(targetServer)) {
            grantKeyAllLocal(crateId, amount, "KEYALL", sender.getName());
            for (String server : plugin.getProxyServerNames()) {
                if (server == null || server.isBlank()) continue;
                if (server.equalsIgnoreCase(getLocalServerName())) continue;
                sendProxyKeyAll(sender, server, crateId, amount);
            }
            return;
        }
        if (targetServer.equalsIgnoreCase(getLocalServerName())) {
            grantKeyAllLocal(crateId, amount, "KEYALL", sender.getName());
            return;
        }
        sendProxyKeyAll(sender, targetServer, crateId, amount);
    }

    public void handleForwardedKeyAll(String crateId, int amount, String actor, String sourceServer,
                                      String titleText, String subtitleText) {
        if (crateId == null || crateId.isBlank() || amount <= 0) return;
        String src = sourceServer == null || sourceServer.isBlank() ? "KEYALL" : "KEYALL@" + sourceServer;
        grantKeyAllLocal(crateId, amount, src, actor == null || actor.isBlank() ? "SYSTEM" : actor);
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
        ItemStack f = blankGlassFiller();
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
        inv.setItem(49, nav("&#FF0000&lClose", Material.SKULL_BANNER_PATTERN));
        viewer.openInventory(inv);
    }

    private void openKeyHistoryDetail(Player viewer, UUID target, String targetName, int returnPage, KeyGrantLog log) {
        Inventory inv = Bukkit.createInventory(new KeyHistoryDetailHolder(target, targetName, returnPage, log), GUI_SIZE,
                ChatUtils.colorize("&#888888Manage Key Log"));
        ItemStack f = blankGlassFiller();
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
        String title = TextUtil.stripLegacyColors(crate.displayName);
        if (title.isBlank()) {
            title = crate.id;
        }
        Inventory inv = Bukkit.createInventory(new OpenHolder(crate.id), size, TextUtil.parseGuiTitle(title));
        fillCratePattern(inv);
        for (int i = 0; i < rewardSlots.size() && i < crate.rewards.size(); i++) {
            inv.setItem(rewardSlots.get(i), prepareCrateReward(crate.rewards.get(i)));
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
            inv.setItem(rewardSlots.get(i), prepareCrateReward(crate.rewards.get(i)));
        }
        player.openInventory(inv);
    }

    private void openGuiEditor(Player player) {
        int size = getCrateGuiSize();
        Inventory inv = Bukkit.createInventory(new GuiLayoutHolder(), size, ChatUtils.colorize("&#888888Crate GUI Layout Editor"));
        fillCratePattern(inv);
        player.openInventory(inv);
        player.sendMessage(ChatUtils.colorize(prefixed(
                "&#AAAAAA&#FFFFFFLeft-click gray glass &#AAAAAAto pick it up, then place it in slots as filler. "
                        + "&#AAAAAAAny stained glass pane from your inventory also works. "
                        + "&#AAAAAA&#FFFFFFRight-click glass &#AAAAAAto remove one pane. &#AAAAAA&#FFFFFFShift-click &#AAAAAAto turn the brush off. "
                        + "&#FFFFFFEmpty &#AAAAAAslots (no glass) are where crate rewards go.")));
    }

    private void openVirtualKeyEditor(Player player, CrateDefinition crate) {
        String mode = crate.isVirtualKeyEnabled() ? "Virtual" : "Physical";
        Inventory inv = Bukkit.createInventory(new VirtualKeyEditHolder(crate.id), GUI_SIZE,
                ChatUtils.colorize("&#888888" + mode + " Key: " + crate.displayName));
        ItemStack f = blankGlassFiller();
        for (int i = 0; i < GUI_SIZE; i++) inv.setItem(i, f);

        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta im = info.getItemMeta();
        im.displayName(ChatUtils.colorizeGuiItemName("&#FFFF55" + mode + " Key Editor"));
        im.lore(List.of(
                ChatUtils.colorize("&#AAAAAADrag an item from your inventory"),
                ChatUtils.colorize("&#AAAAAAto the slot below to set the key item."),
                ChatUtils.colorize("&#AAAAAAUsed for holograms and physical keys."),
                ChatUtils.colorize(""),
                ChatUtils.colorize("&#AAAAAACurrent: &#FFFFFF" + (crate.virtualKeyItem != null ? itemName(crate.virtualKeyItem) : "&#FF5555None")),
                ChatUtils.colorize("&#AAAAAAVirtual keys: " + (crate.isVirtualKeyEnabled() ? "&#55FF55Yes" : "&#FF5555No")),
                ChatUtils.colorize("&#AAAAAAPhysical keys: " + (!crate.isVirtualKeyEnabled() ? "&#55FF55Yes" : "&#FF5555No"))
        ));
        info.setItemMeta(im);
        inv.setItem(10, info);

        ItemStack toggle = new ItemStack(crate.isVirtualKeyEnabled() ? Material.LIME_DYE : Material.GRAY_DYE);
        ItemMeta tm = toggle.getItemMeta();
        tm.displayName(ChatUtils.colorizeGuiItemName(crate.isVirtualKeyEnabled() ? "&#55FF55Virtual Keys: Enabled" : "&#AAAAAAVirtual Keys: Disabled"));
        tm.lore(List.of(
                ChatUtils.colorize("&#FFFF55Click to toggle virtual/physical"),
                ChatUtils.colorize("&#AAAAAADefault is virtual (no inventory item)")
        ));
        toggle.setItemMeta(tm);
        inv.setItem(16, toggle);

        if (crate.virtualKeyItem != null) {
            inv.setItem(13, crate.virtualKeyItem.clone());
        } else if (!crate.isVirtualKeyEnabled()) {
            inv.setItem(13, createPhysicalKeyStack(crate, 1));
        }

        player.openInventory(inv);
    }

    private void openConfirmGui(Player player, CrateDefinition crate, ItemStack reward) {
        ItemStack cleaned = prepareCrateReward(reward);
        Inventory inv = Bukkit.createInventory(new ConfirmHolder(crate.id, cleaned.clone()), GUI_SIZE,
                TextUtil.parseGuiTitle("Confirm Purchase"));
        ItemStack f = blankGlassFiller();
        for (int i = 0; i < GUI_SIZE; i++) inv.setItem(i, f);

        ItemStack confirm = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
        ItemMeta cm = confirm.getItemMeta();
        cm.displayName(ChatUtils.colorizeGuiItemName(TextUtil.GUI_CONFIRM_COLOR + "&lConfirm"));
        cm.lore(TextUtil.parseGuiLoreList(List.of(
                "&8Crates",
                "&7",
                TextUtil.guiConfirmInformationHeader(),
                "&#FFFFFFConfirm this purchase",
                "&7",
                TextUtil.guiConfirmClickLine("to confirm"))));
        confirm.setItemMeta(cm);

        ItemStack cancel = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta xm = cancel.getItemMeta();
        xm.displayName(ChatUtils.colorizeGuiItemName("&#FF0000&lCancel"));
        xm.lore(TextUtil.parseGuiLoreList(List.of(
                "&8Crates",
                "&7",
                "&#FF0000Information:",
                "&#FFFFFFCancel this purchase",
                "&7",
                TextUtil.guiClickLine("to cancel"))));
        cancel.setItemMeta(xm);

        inv.setItem(SLOT_CONFIRM, confirm);
        inv.setItem(SLOT_ITEM, cleaned.clone());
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

            int keys = playerKeyCount(player, crate);
            if (keys < 1) {
                notifyNotEnoughKeys(player, crate);
                return;
            }
            openConfirmGui(player, crate, prepareCrateReward(chosen));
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
            if (playerKeyCount(player, crate) < 1) {
                notifyNotEnoughKeys(player, crate);
                player.closeInventory();
                return;
            }
            if (!consumePlayerKey(player, crate)) {
                notifyNotEnoughKeys(player, crate);
                player.closeInventory();
                return;
            }
            saveData();
            ItemStack reward = confirmHolder.reward.clone();
            Map<Integer, ItemStack> remains = player.getInventory().addItem(reward);
            if (!remains.isEmpty()) {
                for (ItemStack left : remains.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), left);
                }
            }
            if (effectService != null && crate.location != null) {
                effectService.playPurchaseAnimation(player, crate.id, reward, crate.location, crate.effects);
            }
            notifyRewardReceived(player, crate, reward);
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
                crate.setVirtualKeyEnabled(!crate.isVirtualKeyEnabled());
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
                    ItemStack clicked = event.getCurrentItem();
                    if (isLayoutGlass(clicked)) {
                        event.setCancelled(true);
                        guiLayoutFillerMaterial.put(pid, clicked.getType());
                        for (int i = 0; i < topSize; i++) {
                            ItemStack slotItem = top.getItem(i);
                            if (slotItem == null || slotItem.getType() == Material.AIR) {
                                top.setItem(i, layoutFiller(pid));
                            }
                        }
                        return;
                    }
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
            ItemStack cursor = event.getCursor();
            ItemStack cur = top.getItem(slot);
            boolean isGlass = isLayoutGlass(cur);
            boolean cursorGlass = isLayoutGlass(cursor);
            if (cursorGlass && (cur == null || cur.getType() == Material.AIR || isGlass)) {
                guiLayoutFillerMaterial.put(pid, cursor.getType());
                top.setItem(slot, layoutFiller(pid));
                consumeOneFromCursor(event);
                return;
            }
            boolean brush = Boolean.TRUE.equals(guiLayoutGlassBrush.get(pid));
            if (isGlass) {
                if (event.isRightClick()) {
                    top.setItem(slot, null);
                    guiLayoutGlassBrush.remove(pid);
                    return;
                }
                if (cursor == null || cursor.getType() == Material.AIR) {
                    event.setCursor(layoutFiller(pid));
                    top.setItem(slot, null);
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
                top.setItem(slot, layoutFiller(pid));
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

        // GuiLayoutHolder: paint filler glass when dragging layout glass into top slots
        if (holder instanceof GuiLayoutHolder) {
            event.setCancelled(true);
            ItemStack dragged = event.getOldCursor();
            if (!isLayoutGlass(dragged)) {
                for (Map.Entry<Integer, ItemStack> entry : event.getNewItems().entrySet()) {
                    if (isLayoutGlass(entry.getValue())) {
                        dragged = entry.getValue();
                        break;
                    }
                }
            }
            if (!isLayoutGlass(dragged)) {
                return;
            }
            UUID pid = event.getWhoClicked().getUniqueId();
            guiLayoutFillerMaterial.put(pid, dragged.getType());
            for (int slot : event.getRawSlots()) {
                if (slot < topSize) {
                    top.setItem(slot, layoutFiller(pid));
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
            ItemStack template = dropped.clone();
            ItemMeta meta = template.getItemMeta();
            if (meta != null) {
                meta.getPersistentDataContainer().remove(crateKeyId());
                template.setItemMeta(meta);
            }
            crate.virtualKeyItem = template;
        }
        saveData();
        if (event.getPlayer() instanceof Player player) {
            send(player, "messages.physicalkey-saved", "name", crate.displayName);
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
            if (item == null || item.getType() == Material.AIR || isLayoutGlass(item)) continue;
            crate.rewards.add(prepareCrateReward(item));
        }
        saveData();
    }

    private boolean isLayoutGlass(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        Material type = item.getType();
        return type == getFillerMaterial() || type.name().endsWith("_STAINED_GLASS_PANE");
    }

    private void consumeOneFromCursor(InventoryClickEvent event) {
        ItemStack cursor = event.getCursor();
        if (cursor == null || cursor.getType() == Material.AIR) {
            return;
        }
        if (cursor.getAmount() <= 1) {
            event.getView().setCursor(null);
            return;
        }
        cursor.setAmount(cursor.getAmount() - 1);
        event.getView().setCursor(cursor);
    }

    public boolean isCrateInventory(InventoryHolder holder) {
        return holder instanceof CrateHolder;
    }

    @EventHandler
    public void onGuiEditorClose(InventoryCloseEvent event) {
        Inventory inv = event.getInventory();
        if (!(inv.getHolder() instanceof GuiLayoutHolder)) return;
        List<Integer> blocked = new ArrayList<>();
        List<Integer> rewards = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isLayoutGlass(inv.getItem(i))) {
                blocked.add(i);
            } else {
                rewards.add(i);
            }
        }
        UUID editor = event.getPlayer().getUniqueId();
        guiLayoutGlassBrush.remove(editor);
        Material painted = guiLayoutFillerMaterial.remove(editor);
        if (rewards.isEmpty()) {
            if (event.getPlayer() instanceof Player player) {
                player.sendMessage(ChatUtils.colorize(prefixed(
                        "&#FF5555Not saved — leave at least one slot empty for rewards.")));
            }
            return;
        }
        config.set("settings.gui.size", inv.getSize());
        config.set("settings.gui.blocked-slots", blocked);
        // reward-slots takes precedence over blocked-slots when the crate GUI is built, so it must
        // be rewritten here too — otherwise the editor reports "saved" and nothing changes.
        config.set("settings.gui.reward-slots", rewards);
        if (painted != null) {
            config.set("settings.gui.filler-material", painted.name());
        }
        saveCratesConfig();
        if (event.getPlayer() instanceof Player player) {
            player.sendMessage(ChatUtils.colorize(prefixed("&#55FF55Saved crate GUI layout &#888888("
                    + rewards.size() + " reward slots).")));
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

        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.crates.use", label)) {
            player.sendMessage(ChatUtils.permissionDenied());
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(ChatUtils.colorize(prefixed("&#AAAAAAUsage: /" + label + " <create|set|edit|remove|settings|keyall|givekey|gui>")));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && args[1].equalsIgnoreCase("keys")) {
            CrateDefinition crate = crates.get(normalize(args[0]));
            if (crate == null) {
                send(player, "messages.not-found", "name", args[0]);
                return true;
            }
            int count = playerKeyCount(player, crate);
            send(player, "messages.keys-count", "key", keyDisplayName(crate), "amount", String.valueOf(count));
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
                CrateDefinition crate = new CrateDefinition(id, rawName, null, price, new ArrayList<>(),
                        defaultEffects());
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
                // The old physical / physicalitem / virtualkey toggles all set the same
                // thing. They now redirect to /crates key so there is one way to do it.
                if (args.length >= 3 && List.of("physical", "physicalitem", "virtualkey")
                        .contains(args[2].toLowerCase(Locale.ROOT))) {
                    if ("physicalitem".equalsIgnoreCase(args[2])) {
                        openVirtualKeyEditor(player, crate);
                        return true;
                    }
                    player.sendMessage(ChatUtils.colorize(prefixed(
                            "&#FFAA00Moved: use &#FFFFFF/" + label + " key " + id + " mode <virtual|physical|both>")));
                    return true;
                }
                openEditGui(player, crate);
                return true;
            }
            case "key" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                return handleKeyCommand(player, label, args);
            }
            case "help" -> {
                sendCrateHelp(player, label);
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
                if (args.length < 2) {
                    player.sendMessage(ChatUtils.colorize(prefixed(
                            "&#FF5555Usage: /" + label + " keyall <amount> | set <crate> | time <hours> | <crate|all> <amount> [server]")));
                    return true;
                }

                String keyallSub = args[1].toLowerCase(Locale.ROOT);
                if ("set".equals(keyallSub)) {
                    if (args.length < 3) {
                        player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " keyall set <crate>")));
                        return true;
                    }
                    setKeyAllCrate(player, args[2]);
                    return true;
                }
                if ("time".equals(keyallSub)) {
                    if (args.length < 3) {
                        showKeyAllTimer(player);
                        return true;
                    }
                    setKeyAllTimeHours(player, args[2]);
                    return true;
                }

                if (args.length == 2) {
                    try {
                        int amount = Integer.parseInt(args[1]);
                        runKeyAllWithAmount(player, amount);
                        return true;
                    } catch (NumberFormatException ignored) {
                        player.sendMessage(ChatUtils.colorize(prefixed(
                                "&#FF5555Usage: /" + label + " keyall <amount> | set <crate> | time <hours> | <crate|all> <amount> [server]")));
                        return true;
                    }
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

                String targetServer = args.length >= 4 ? args[3] : null;
                for (Map.Entry<String, CrateDefinition> entry : targetCrates.entrySet()) {
                    if (targetServer != null && !targetServer.isBlank()) {
                        dispatchKeyAllToNetwork(player, targetServer, entry.getKey(), amount);
                    } else {
                        grantKeyAllLocal(entry.getKey(), amount, "KEYALL", player.getName());
                    }
                    String keyName = keyDisplayName(entry.getValue());
                    send(player, "messages.keyall-sender", "amount", String.valueOf(amount), "key", keyName);
                }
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
                    MessageUtil.sendPlayerNotFound(player, pfx + "&#FF5555Player not found");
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
                String keyName = keyDisplayName(crate);
                if (crate.isVirtualKeyEnabled()) {
                    addKeys(target.getUniqueId(), id, amount);
                    logKeyGrant(target.getUniqueId(), id, amount, "GIVEKEY", player.getName());
                    saveData();
                } else {
                    Player online = Bukkit.getPlayer(target.getUniqueId());
                    if (online != null && online.isOnline()) {
                        givePhysicalKeys(online, crate, amount);
                        logKeyGrant(target.getUniqueId(), id, amount, "GIVEKEY", player.getName());
                    }
                }
                String targetName = target.getName() == null ? args[1] : target.getName();
                send(player, "messages.givekey-sender", "amount", String.valueOf(amount), "key", keyName, "player", targetName);
                Player online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null && online.isOnline()) {
                    notifyKeyReceived(online, amount, keyName,
                            "messages.givekey-actionbar", "messages.givekey-received", false);
                }
                return true;
            }
            case "settings" -> {
                if (!player.hasPermission("rarutils.crates.admin")) {
                    player.sendMessage(ChatUtils.permissionDenied());
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage(ChatUtils.colorize(prefixed("&#FF5555Usage: /" + label + " settings <crate>")));
                    return true;
                }
                String id = normalize(args[1]);
                if (!crates.containsKey(id)) {
                    send(player, "messages.not-found", "name", args[1]);
                    return true;
                }
                openCrateSettings(player, id);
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

        if (!PlayerCommandAccess.canUse(player, plugin, "rarutils.crates.use", alias)) return Collections.emptyList();

        boolean admin = player.hasPermission("rarutils.crates.admin");
        if (args.length == 1) {
            // Player-facing verbs first; admin verbs only for admins. Crate ids stay
            // available as a shorthand for /crates <id>.
            List<String> options = new ArrayList<>(List.of("help", "list"));
            if (admin) {
                options.addAll(List.of("create", "remove", "set", "edit", "settings",
                        "gui", "key", "givekey", "keyall"));
            }
            options.addAll(crates.keySet());
            return partial(args[0], options);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gui")) {
            return partial(args[1], List.of("edit", "27", "36", "45", "54"));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("key")) {
            return partial(args[1], new ArrayList<>(crates.keySet()));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("key")) {
            return partial(args[2], KEY_PROPERTIES);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("key")) {
            return switch (args[2].toLowerCase(Locale.ROOT)) {
                case "mode" -> partial(args[3], List.of("virtual", "physical", "both"));
                case "material" -> partial(args[3],
                        List.of("CANDLE", "TRIPWIRE_HOOK", "NETHER_STAR", "PAPER", "AMETHYST_SHARD", "ECHO_SHARD"));
                case "color" -> partial(args[3],
                        List.of("#AAAAAA", "#55AAFF", "#C084FC", "#FF9500", "#FF3EB5", "#FFAA00"));
                case "model" -> partial(args[3], List.of("none",
                        CrateTemplates.NAMESPACE + ":key_common", CrateTemplates.NAMESPACE + ":key_rare",
                        CrateTemplates.NAMESPACE + ":key_epic", CrateTemplates.NAMESPACE + ":key_legendary",
                        CrateTemplates.NAMESPACE + ":key_mythic"));
                case "where" -> partial(args[3], List.of("/warp crates", "/spawn"));
                case "command" -> partial(args[3], List.of("/crates"));
                default -> Collections.emptyList();
            };
        }
        if (args.length == 2 && List.of("set", "edit", "remove", "settings", "keyall", "givekey").contains(args[0].toLowerCase(Locale.ROOT))) {
            if (args[0].equalsIgnoreCase("givekey")) {
                List<String> names = new ArrayList<>();
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return partial(args[1], names);
            }
            return partial(args[1], new ArrayList<>(crates.keySet()));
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
        if (args.length == 2 && args[0].equalsIgnoreCase("keyall")) {
            List<String> options = new ArrayList<>(List.of("set", "time", "1", "2", "3", "5", "10", "25", "50", "100", "all"));
            options.addAll(crates.keySet());
            return partial(args[1], options);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("keyall") && "set".equalsIgnoreCase(args[1])) {
            return partial(args[2], new ArrayList<>(crates.keySet()));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("keyall") && "time".equalsIgnoreCase(args[1])) {
            return partial(args[2], List.of("1", "2", "3", "6", "12", "24", "48", "off"));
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

    private static final class PendingKeyAllNotify {
        private final String crateId;
        private final int amount;
        private final String keyName;
        private final boolean physical;

        private PendingKeyAllNotify(String crateId, int amount, String keyName, boolean physical) {
            this.crateId = crateId;
            this.amount = amount;
            this.keyName = keyName;
            this.physical = physical;
        }

        private String crateId() {
            return crateId;
        }

        private int amount() {
            return amount;
        }

        private String keyName() {
            return keyName;
        }

        private boolean physical() {
            return physical;
        }

        private Map<String, Object> serialize() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("crate", crateId);
            map.put("amount", amount);
            map.put("display-name", keyName);
            map.put("physical", physical);
            return map;
        }

        private static PendingKeyAllNotify fromMap(Map<?, ?> raw) {
            if (raw == null) {
                return null;
            }
            Object crateRaw = raw.get("crate");
            if (crateRaw == null) {
                return null;
            }
            String crateId = String.valueOf(crateRaw).toLowerCase(Locale.ROOT);
            int amount = Math.max(1, toInt(raw.get("amount"), 1));
            String keyName = raw.get("display-name") == null ? crateId : String.valueOf(raw.get("display-name"));
            boolean physical = Boolean.TRUE.equals(raw.get("physical"));
            return new PendingKeyAllNotify(crateId, amount, keyName, physical);
        }

        private static int toInt(Object value, int fallback) {
            if (value instanceof Number number) {
                return number.intValue();
            }
            try {
                return Integer.parseInt(String.valueOf(value));
            } catch (NumberFormatException ex) {
                return fallback;
            }
        }
    }

    private static final class CrateDefinition {
        private final String id;
        private String displayName;
        private Location location;
        private double keyPrice;
        private final List<ItemStack> rewards;
        private CrateEffectsSettings effects;
        private ItemStack virtualKeyItem;
        private CrateKeySettings keySettings;

        private CrateDefinition(String id, String displayName, Location location, double keyPrice, List<ItemStack> rewards,
                                CrateEffectsSettings effects) {
            this.id = id;
            this.displayName = displayName;
            this.location = location;
            this.keyPrice = keyPrice;
            this.rewards = rewards;
            this.effects = effects == null ? new CrateEffectsSettings() : effects.copy();
            this.virtualKeyItem = null;
            this.keySettings = new CrateKeySettings();
        }

        /** Virtual keys are a stored balance; the inverse is a carryable item. */
        private boolean isVirtualKeyEnabled() {
            return keySettings.getMode().allowsVirtual();
        }

        private void setVirtualKeyEnabled(boolean enabled) {
            keySettings.setMode(enabled ? CrateKeySettings.Mode.VIRTUAL : CrateKeySettings.Mode.PHYSICAL);
        }

        private static CrateDefinition fromSection(ConfigurationSection sec, String id,
                                                     ConfigurationSection effectDefaults,
                                                     ConfigurationSection keyDefaults) {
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
            CrateDefinition def = new CrateDefinition(id.toLowerCase(Locale.ROOT), display, loc, price, rewards,
                    CrateEffectsSettings.fromSection(sec.getConfigurationSection("effects"), effectDefaults));
            def.keySettings = CrateKeySettings.fromSection(sec.getConfigurationSection("key"), keyDefaults);
            // Legacy configs stored the mode as a boolean; honour it only when the
            // newer key.mode is absent, otherwise key.mode wins.
            if (!sec.contains("key.mode") && sec.contains("virtual-key.enabled")) {
                def.setVirtualKeyEnabled(sec.getBoolean("virtual-key.enabled", true));
            }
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
            keySettings.write(sec.createSection("key"));
            if (virtualKeyItem != null) {
                sec.set("virtual-key.item", virtualKeyItem.serialize());
            } else {
                sec.set("virtual-key.item", null);
            }
            ConfigurationSection effectsSec = sec.createSection("effects");
            effects.write(effectsSec);
        }
    }
}

