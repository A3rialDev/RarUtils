package net.rarsmp.rarutils.spoof;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chat.ChatFormatService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fake ("spoofed") players: packet-level tablist entries with generated
 * usernames and weighted cosmetic ranks. They have no entity in the world
 * (nothing to see or hit) and periodically chat casual lines so they read as
 * real players. Managed with /spoof add|remove|clear|list.
 */
public final class SpoofPlayerService implements Listener {

    /** rank key -> chat/tab prefix, weighted so most bots are plain members. */
    private record RankChoice(String key, String prefix, int weight) {
    }

    private static final List<RankChoice> RANKS = List.of(
            new RankChoice("default", "&#A2A8B4&lMEMBER &7", 87),
            new RankChoice("donut+", "&#FF9500&lRAR+ &#FF9500", 10),
            new RankChoice("media", "&#F73F9B&lMEDIA &#F73F9B", 3));

    public record SpoofPlayer(UUID uuid, String name, String rankKey, String prefix, int ping,
                              String skinValue, String skinSignature) {
        public SpoofPlayer withSkin(String value, String signature) {
            return new SpoofPlayer(uuid, name, rankKey, prefix, ping, value, signature);
        }
    }

    /**
     * Fraction of the roster that should be online at each real hour of day —
     * quiet mornings, busier midday, evening/night peak.
     */
    private static final double[] HOURLY_CURVE = {
            0.65, 0.55, 0.45, 0.30, 0.22, 0.20, // 00-05
            0.25, 0.28, 0.30, 0.30, 0.32, 0.35, // 06-11
            0.50, 0.55, 0.60, 0.62, 0.68, 0.75, // 12-17
            0.80, 0.88, 0.95, 1.00, 0.95, 0.80  // 18-23
    };

    private final RarUtils plugin;
    private final Map<UUID, SpoofPlayer> spoofed = new ConcurrentHashMap<>();
    private final java.util.Set<UUID> online = ConcurrentHashMap.newKeySet();
    private final SpoofNpcService npcs;
    private final SpoofSkinPool skinPool;
    private BukkitTask chatTask;
    private BukkitTask churnTask;
    private BukkitTask populationTask;
    private long nextChatAtMs;
    private UUID lastSpeaker;
    private boolean dynamicPopulation = true;

    /**
     * How exposed the bots are:
     * LOW    — tab list + chat only,
     * MEDIUM — plus multiplayer server-list count & hover sample,
     * HIGH   — plus NPC bodies walking around spawn.
     */
    public enum Visibility {
        LOW, MEDIUM, HIGH;

        public Visibility next() {
            Visibility[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    // GUI-editable settings, persisted in data/spoof.yml
    private boolean chatEnabled = true;
    private long chatMinSeconds = 45L;
    private long chatMaxSeconds = 160L;
    private boolean visible;
    private Visibility visibility = Visibility.MEDIUM;

    public SpoofPlayerService(RarUtils plugin) {
        this.plugin = plugin;
        this.npcs = new SpoofNpcService(plugin);
        this.skinPool = new SpoofSkinPool(plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getPluginManager().registerEvents(new SpoofServerListListener(plugin), plugin);
        load();
        // Fetch real skins off-thread, then give every bot a real skin and re-send the tab entries.
        skinPool.load(this::backfillSkins);
    }

    /** Assigns a real skin to every bot that lacks one, then refreshes their tab entries. */
    private void backfillSkins() {
        List<SpoofPlayer> updated = new ArrayList<>();
        for (SpoofPlayer bot : spoofed.values()) {
            if (bot.skinValue() != null && !bot.skinValue().isBlank()) {
                continue;
            }
            SpoofSkinPool.Skin skin = skinPool.random();
            if (skin == null) {
                continue;
            }
            SpoofPlayer withSkin = bot.withSkin(skin.value(), skin.signature());
            spoofed.put(bot.uuid(), withSkin);
            if (online.contains(bot.uuid())) {
                updated.add(withSkin);
            }
        }
        if (!updated.isEmpty()) {
            // Re-send the tab entries so the skins appear without a rejoin.
            broadcastRemove(updated.stream().map(SpoofPlayer::uuid).toList());
            broadcastAdd(updated);
            save();
        }
    }

    public boolean isChatEnabled() {
        return chatEnabled;
    }

    public void setChatEnabled(boolean enabled) {
        this.chatEnabled = enabled;
        save();
    }

    public long chatMinSeconds() {
        return chatMinSeconds;
    }

    public long chatMaxSeconds() {
        return chatMaxSeconds;
    }

    public void setChatInterval(long minSeconds, long maxSeconds) {
        this.chatMinSeconds = Math.max(10L, minSeconds);
        this.chatMaxSeconds = Math.max(this.chatMinSeconds + 5L, maxSeconds);
        scheduleNextChat();
        save();
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
        if (visible && isSupported()) {
            npcs.spawnAll(list(), npcMax(), 0.55);
            ensureChurnTask();
        } else {
            npcs.despawnAll();
            if (churnTask != null) {
                churnTask.cancel();
                churnTask = null;
            }
        }
        save();
    }

    public Visibility visibility() {
        return visibility;
    }

    /** True when bots should be counted in the multiplayer server list (MEDIUM and up). */
    public boolean isServerListEnabled() {
        return visibility != Visibility.LOW;
    }

    /** Applies a visibility preset: LOW = tab only, MEDIUM = + server list, HIGH = + bodies. */
    public void setVisibilityLevel(Visibility level) {
        this.visibility = level == null ? Visibility.MEDIUM : level;
        setVisible(this.visibility == Visibility.HIGH);
    }

    public int bodyCount() {
        return npcs.bodyCount();
    }

    /** Find a currently-online bot by name (offline roster bots don't count). */
    public SpoofPlayer findByName(String name) {
        if (name == null) {
            return null;
        }
        for (SpoofPlayer bot : list()) {
            if (bot.name().equalsIgnoreCase(name)) {
                return bot;
            }
        }
        return null;
    }

    /** Find a currently-online bot by uuid (offline roster bots don't count). */
    public SpoofPlayer findByUuid(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        for (SpoofPlayer bot : list()) {
            if (bot.uuid().equals(uuid)) {
                return bot;
            }
        }
        return null;
    }

    private int npcMax() {
        return Math.max(1, plugin.getConfig().getInt("spoof.npc-max", 30));
    }

    /** Current max number of NPC bodies (admin-configurable via /adminsettings). */
    public int getNpcMax() {
        return npcMax();
    }

    /**
     * Sets the NPC body cap (clamped 0..200), persists it, and re-applies live:
     * when spoof is visible the on-screen bodies are re-spawned toward the new cap.
     */
    public void setNpcMax(int value) {
        int clamped = Math.max(0, Math.min(200, value));
        plugin.getConfig().set("spoof.npc-max", clamped);
        plugin.saveConfig();
        if (visible && isSupported()) {
            npcs.despawnAll();
            npcs.spawnAll(list(), npcMax(), 0.55);
        }
    }

    private void ensureChurnTask() {
        if (churnTask != null && !churnTask.isCancelled()) {
            return;
        }
        long ticks = Math.max(600L, plugin.getConfig().getLong("spoof.churn-interval-seconds", 180L) * 20L);
        churnTask = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> {
                    if (visible && !spoofed.isEmpty()) {
                        npcs.churn(list(), npcMax());
                    }
                }, ticks, ticks);
    }

    public boolean isSupported() {
        return Bukkit.getPluginManager().getPlugin("packetevents") != null
                && net.rarsmp.rarutils.integration.PacketEventsSupport.isOnClasspath();
    }

    /** Bots currently shown as online (the day-curve subset of the roster). */
    public int count() {
        return online.size();
    }

    public int rosterSize() {
        return spoofed.size();
    }

    public boolean isDynamicPopulation() {
        return dynamicPopulation;
    }

    public void setDynamicPopulation(boolean dynamic) {
        this.dynamicPopulation = dynamic;
        adjustPopulation(Integer.MAX_VALUE);
        save();
    }

    /** Online bots only — everything visible (tab, chat, bodies) uses this. */
    public List<SpoofPlayer> list() {
        List<SpoofPlayer> out = new ArrayList<>(online.size());
        for (UUID uuid : online) {
            SpoofPlayer bot = spoofed.get(uuid);
            if (bot != null) {
                out.add(bot);
            }
        }
        return out;
    }

    private int populationTarget() {
        if (spoofed.isEmpty()) {
            return 0;
        }
        if (!dynamicPopulation) {
            return spoofed.size();
        }
        int hour = java.time.LocalTime.now().getHour();
        double jitter = ThreadLocalRandom.current().nextDouble(0.93, 1.07);
        int target = (int) Math.round(spoofed.size() * HOURLY_CURVE[hour] * jitter);
        return Math.max(spoofed.isEmpty() ? 0 : 1, Math.min(spoofed.size(), target));
    }

    /** Move the online set toward the target by at most maxSteps joins/leaves. */
    private void adjustPopulation(int maxSteps) {
        int target = populationTarget();
        int steps = 0;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (online.size() < target) {
            List<SpoofPlayer> offline = spoofed.values().stream()
                    .filter(bot -> !online.contains(bot.uuid()))
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
            java.util.Collections.shuffle(offline);
            List<SpoofPlayer> joining = new ArrayList<>();
            for (SpoofPlayer bot : offline) {
                if (online.size() + joining.size() >= target || steps >= maxSteps) {
                    break;
                }
                joining.add(bot);
                steps++;
            }
            for (SpoofPlayer bot : joining) {
                online.add(bot.uuid());
            }
            broadcastAdd(joining);
            if (visible && isSupported()) {
                for (SpoofPlayer bot : joining) {
                    if (npcs.bodyCount() < npcMax() && random.nextDouble() < 0.55) {
                        npcs.spawnOne(bot);
                    }
                }
            }
        } else if (online.size() > target) {
            List<UUID> leaving = new ArrayList<>();
            List<UUID> shuffled = new ArrayList<>(online);
            java.util.Collections.shuffle(shuffled);
            for (UUID uuid : shuffled) {
                if (online.size() - leaving.size() <= target || steps >= maxSteps) {
                    break;
                }
                leaving.add(uuid);
                steps++;
            }
            for (UUID uuid : leaving) {
                online.remove(uuid);
                npcs.despawn(uuid);
            }
            broadcastRemove(leaving);
        }
    }

    private void ensurePopulationTask() {
        if (populationTask != null && !populationTask.isCancelled()) {
            return;
        }
        // every ~90s a couple of bots drift in or out toward the hourly target
        populationTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (spoofed.isEmpty()) {
                return;
            }
            adjustPopulation(ThreadLocalRandom.current().nextInt(1, 4));
        }, 20L * 90L, 20L * 90L);
    }

    public int add(int amount) {
        int capped = Math.min(amount, 1000 - spoofed.size());
        if (capped <= 0) {
            return 0;
        }
        Set<String> taken = new HashSet<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            taken.add(online.getName().toLowerCase(Locale.ROOT));
        }
        for (SpoofPlayer bot : spoofed.values()) {
            taken.add(bot.name().toLowerCase(Locale.ROOT));
        }

        List<SpoofPlayer> created = new ArrayList<>(capped);
        for (int i = 0; i < capped; i++) {
            String name = SpoofNameGenerator.next(taken);
            taken.add(name.toLowerCase(Locale.ROOT));
            RankChoice rank = pickRank();
            SpoofSkinPool.Skin skin = skinPool.random();
            SpoofPlayer bot = new SpoofPlayer(UUID.randomUUID(), name, rank.key(), rank.prefix(),
                    ThreadLocalRandom.current().nextInt(18, 120),
                    skin != null ? skin.value() : null, skin != null ? skin.signature() : null);
            spoofed.put(bot.uuid(), bot);
            created.add(bot);
        }
        // Bring every newly-added bot online immediately so `/spoof add N` shows exactly +N online.
        // (Previously it snapped to the day-curve subset, e.g. add 100 at a quiet hour -> only 20.)
        for (SpoofPlayer bot : created) {
            online.add(bot.uuid());
        }
        broadcastAdd(created);
        if (visible && isSupported()) {
            for (SpoofPlayer bot : created) {
                if (npcs.bodyCount() < npcMax() && ThreadLocalRandom.current().nextDouble() < 0.55) {
                    npcs.spawnOne(bot);
                }
            }
            ensureChurnTask();
        }
        // A manual add is an explicit count, so switch off the day-curve drift that would otherwise
        // trim the roster back down. Re-enable it in the spoof GUI for realistic day/night numbers.
        dynamicPopulation = false;
        ensureChatTask();
        ensurePopulationTask();
        save();
        return created.size();
    }

    public int remove(int amount) {
        List<UUID> victims = new ArrayList<>();
        for (UUID uuid : spoofed.keySet()) {
            if (victims.size() >= amount) {
                break;
            }
            victims.add(uuid);
        }
        if (victims.isEmpty()) {
            return 0;
        }
        List<UUID> shown = new ArrayList<>();
        victims.forEach(uuid -> {
            spoofed.remove(uuid);
            npcs.despawn(uuid);
            if (online.remove(uuid)) {
                shown.add(uuid);
            }
        });
        broadcastRemove(shown);
        adjustPopulation(Integer.MAX_VALUE);
        save();
        return victims.size();
    }

    public int clear() {
        int removed = spoofed.size();
        if (removed > 0) {
            npcs.despawnAll();
            broadcastRemove(new ArrayList<>(online));
            online.clear();
            spoofed.clear();
            save();
        }
        return removed;
    }

    public void shutdown() {
        if (chatTask != null) {
            chatTask.cancel();
            chatTask = null;
        }
        if (churnTask != null) {
            churnTask.cancel();
            churnTask = null;
        }
        if (populationTask != null) {
            populationTask.cancel();
            populationTask = null;
        }
        if (isSupported()) {
            npcs.despawnAll();
            if (!online.isEmpty()) {
                broadcastRemove(new ArrayList<>(online));
            }
        }
        // entries stay in the data file so they come back after restart
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (spoofed.isEmpty() || !isSupported()) {
            return;
        }
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries = new ArrayList<>();
        for (SpoofPlayer bot : list()) {
            entries.add(toInfo(bot));
        }
        if (!entries.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(event.getPlayer(), addWrapper(entries));
        }
        if (visible) {
            npcs.showToPlayer(event.getPlayer());
        }
    }

    private RankChoice pickRank() {
        int total = RANKS.stream().mapToInt(RankChoice::weight).sum();
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (RankChoice rank : RANKS) {
            roll -= rank.weight();
            if (roll < 0) {
                return rank;
            }
        }
        return RANKS.get(0);
    }

    private void broadcastAdd(List<SpoofPlayer> bots) {
        if (bots.isEmpty() || !isSupported()) {
            return;
        }
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries = new ArrayList<>(bots.size());
        for (SpoofPlayer bot : bots) {
            entries.add(toInfo(bot));
        }
        WrapperPlayServerPlayerInfoUpdate wrapper = addWrapper(entries);
        for (Player player : Bukkit.getOnlinePlayers()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, wrapper);
        }
    }

    private void broadcastRemove(List<UUID> uuids) {
        if (uuids.isEmpty() || !isSupported()) {
            return;
        }
        WrapperPlayServerPlayerInfoRemove remove = new WrapperPlayServerPlayerInfoRemove(uuids);
        for (Player player : Bukkit.getOnlinePlayers()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, remove);
        }
    }

    private WrapperPlayServerPlayerInfoUpdate.PlayerInfo toInfo(SpoofPlayer bot) {
        Component displayName = TextUtil.parse(bot.prefix() + bot.name());
        UserProfile profile = new UserProfile(bot.uuid(), bot.name());
        if (bot.skinValue() != null && !bot.skinValue().isBlank()) {
            profile.getTextureProperties().add(
                    new TextureProperty("textures", bot.skinValue(), bot.skinSignature()));
        }
        return new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                profile,
                true,
                bot.ping(),
                GameMode.SURVIVAL,
                displayName,
                null);
    }

    private WrapperPlayServerPlayerInfoUpdate addWrapper(List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries) {
        return new WrapperPlayServerPlayerInfoUpdate(EnumSet.of(
                WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LATENCY,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_DISPLAY_NAME),
                entries);
    }

    // ---- chat simulation ----

    private void ensureChatTask() {
        if (chatTask != null && !chatTask.isCancelled()) {
            return;
        }
        scheduleNextChat();
        chatTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickChat, 100L, 100L);
    }

    private void scheduleNextChat() {
        long min = Math.max(10L, chatMinSeconds);
        long max = Math.max(min + 5L, chatMaxSeconds);
        nextChatAtMs = System.currentTimeMillis()
                + ThreadLocalRandom.current().nextLong(min * 1000L, max * 1000L);
    }

    private void tickChat() {
        if (spoofed.isEmpty()) {
            if (chatTask != null) {
                chatTask.cancel();
                chatTask = null;
            }
            return;
        }
        if (Bukkit.getOnlinePlayers().isEmpty()
                || !chatEnabled
                || System.currentTimeMillis() < nextChatAtMs) {
            return;
        }
        scheduleNextChat();

        List<SpoofPlayer> bots = new ArrayList<>(spoofed.values());
        SpoofPlayer speaker = bots.get(ThreadLocalRandom.current().nextInt(bots.size()));
        if (bots.size() > 1 && speaker.uuid().equals(lastSpeaker)) {
            speaker = bots.get(ThreadLocalRandom.current().nextInt(bots.size()));
        }
        lastSpeaker = speaker.uuid();

        String format = plugin.getChatConfig() != null
                ? plugin.getChatConfig().getString("format", "{prefix}{name}{tag} &8» {message_color}{suffix}{message}")
                : "{prefix}{name} &8» &f{message}";
        String message = SpoofChatGenerator.next();
        Component rendered;
        if (plugin.getFeatureManager().isEnabled("chatformat")) {
            rendered = new ChatFormatService(plugin).renderSpoof(speaker, message);
        } else {
            String line = format
                    .replace("{prefix}", speaker.prefix())
                    .replace("{tag}", "")
                    .replace("{suffix}", "")
                    .replace("{message_color}", resolveSpoofMessageColor(speaker.prefix()))
                    .replace("{name}", speaker.name())
                    .replace("{message}", message);
            rendered = TextUtil.parse(line);
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(rendered);
        }
    }

    // ---- persistence ----

    private File dataFile() {
        return new File(plugin.getDataFolder(), "data/spoof.yml");
    }

    private void load() {
        File file = dataFile();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration data = YamlConfiguration.loadConfiguration(file);
        chatEnabled = data.getBoolean("settings.chat-enabled", true);
        chatMinSeconds = data.getLong("settings.chat-min-seconds", 45L);
        chatMaxSeconds = data.getLong("settings.chat-max-seconds", 160L);
        visible = data.getBoolean("settings.visible", false);
        try {
            visibility = Visibility.valueOf(data.getString("settings.visibility-level",
                    visible ? "HIGH" : "MEDIUM").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            visibility = visible ? Visibility.HIGH : Visibility.MEDIUM;
        }
        dynamicPopulation = data.getBoolean("settings.dynamic-population", true);
        for (String entry : data.getStringList("players")) {
            String[] parts = entry.split("\\|", -1);
            if (parts.length < 3) {
                continue;
            }
            String rankKey = parts[2];
            String prefix = RANKS.stream()
                    .filter(rank -> rank.key().equals(rankKey))
                    .map(RankChoice::prefix)
                    .findFirst()
                    .orElse(RANKS.get(0).prefix());
            try {
                UUID uuid = UUID.fromString(parts[0]);
                String skinValue = parts.length > 3 && !parts[3].isBlank() ? parts[3] : null;
                String skinSignature = parts.length > 4 && !parts[4].isBlank() ? parts[4] : null;
                spoofed.put(uuid, new SpoofPlayer(uuid, parts[1], rankKey, prefix,
                        ThreadLocalRandom.current().nextInt(18, 120), skinValue, skinSignature));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (!spoofed.isEmpty()) {
            // delay first display until packetevents + players are ready
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                adjustPopulation(Integer.MAX_VALUE);
                ensureChatTask();
                ensurePopulationTask();
                if (visible && isSupported()) {
                    npcs.spawnAll(list(), npcMax(), 0.55);
                    ensureChurnTask();
                }
            }, 60L);
        }
    }

    private void save() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("settings.chat-enabled", chatEnabled);
        data.set("settings.chat-min-seconds", chatMinSeconds);
        data.set("settings.chat-max-seconds", chatMaxSeconds);
        data.set("settings.visible", visible);
        data.set("settings.visibility-level", visibility.name());
        data.set("settings.dynamic-population", dynamicPopulation);
        List<String> entries = new ArrayList<>(spoofed.size());
        for (SpoofPlayer bot : spoofed.values()) {
            entries.add(bot.uuid() + "|" + bot.name() + "|" + bot.rankKey() + "|"
                    + (bot.skinValue() == null ? "" : bot.skinValue()) + "|"
                    + (bot.skinSignature() == null ? "" : bot.skinSignature()));
        }
        data.set("players", entries);
        File file = dataFile();
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try {
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Failed to save spoof players: " + ex.getMessage());
        }
    }

    private static String resolveSpoofMessageColor(String prefix) {
        String color = TextUtil.extractLastLegacyColor(prefix);
        return color == null || color.isBlank() ? "&f" : color;
    }
}
