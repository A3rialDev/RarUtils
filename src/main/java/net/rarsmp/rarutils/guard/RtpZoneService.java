package net.rarsmp.rarutils.guard;

import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.service.RtpTeleportService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RtpZoneService implements Listener {

    private static final Duration LONG_STAY = Duration.ofDays(1);
    private static final Title.Times STATIC_UPDATE_TIMES = Title.Times.times(Duration.ZERO, LONG_STAY, Duration.ZERO);

    private final RarUtils plugin;
    private final Map<String, Integer> countdowns = new HashMap<>();
    private final Map<String, Set<UUID>> inside = new HashMap<>();
    private final Map<UUID, Integer> lastDisplayedSecond = new HashMap<>();
    private final Map<UUID, Title> lastCountdownTitle = new HashMap<>();
    private final Set<UUID> showingCountdown = new HashSet<>();
    private final Set<UUID> zoneRtpPending = ConcurrentHashMap.newKeySet();
    private final Set<UUID> showingFightTitle = ConcurrentHashMap.newKeySet();
    private BukkitTask task;

    public RtpZoneService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        inside.clear();
        showingCountdown.clear();
        lastDisplayedSecond.clear();
        lastCountdownTitle.clear();
        zoneRtpPending.clear();
        showingFightTitle.clear();
    }

    /** Clears guard-zone RTP guard after a failed teleport. */
    public void clearZoneRtpPending(Player player) {
        if (player != null) {
            zoneRtpPending.remove(player.getUniqueId());
            showingFightTitle.remove(player.getUniqueId());
        }
    }

    public boolean isZoneRtpPending(Player player) {
        return player != null && zoneRtpPending.contains(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player player = event.getPlayer();
            if (!isInsideAnyRtpZone(player)) {
                forceClearTitle(player);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player player = event.getPlayer();
        if (isInsideAnyRtpZone(player) || shouldSkipZoneTitles(player.getUniqueId())) {
            return;
        }
        fadeOutTitle(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player player = event.getPlayer();
            if (isInsideAnyRtpZone(player) || shouldSkipZoneTitles(player.getUniqueId())) {
                return;
            }
            fadeOutTitle(player);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        showingCountdown.remove(uuid);
        lastDisplayedSecond.remove(uuid);
        lastCountdownTitle.remove(uuid);
        zoneRtpPending.remove(uuid);
        showingFightTitle.remove(uuid);
    }

    private boolean shouldSkipZoneTitles(UUID uuid) {
        return zoneRtpPending.contains(uuid) || showingFightTitle.contains(uuid);
    }

    /** Called from guard presence — clears title when outside all RTP regions. */
    public void refreshPresence(Player player) {
        if (!isInsideAnyRtpZone(player) && !shouldSkipZoneTitles(player.getUniqueId())) {
            fadeOutTitle(player);
        }
    }

    private boolean isInsideAnyRtpZone(Player player) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return false;
        }
        for (GuardRegion zone : guard.rtpZones()) {
            if (!isActiveRtpZone(zone)) {
                continue;
            }
            if (zone.contains(player.getLocation())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isActiveRtpZone(GuardRegion zone) {
        return zone.isBounded();
    }

    private void tick() {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        FileConfiguration config = plugin.getGuardConfig();
        Set<UUID> currentlyInside = new HashSet<>();

        for (GuardRegion zone : guard.rtpZones()) {
            if (!isActiveRtpZone(zone)) {
                continue;
            }

            String id = zone.id().toLowerCase();
            Set<UUID> prev = inside.getOrDefault(id, Set.of());
            Set<UUID> members = new HashSet<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (zone.contains(online.getLocation())) {
                    members.add(online.getUniqueId());
                }
            }
            currentlyInside.addAll(members);

            int seconds = countdowns.getOrDefault(id, defaultCountdown());

            for (UUID uuid : members) {
                if (shouldSkipZoneTitles(uuid)) {
                    continue;
                }
                if (!prev.contains(uuid)) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null) {
                        onEnterZone(p, config, seconds);
                    }
                }
            }
            for (UUID uuid : prev) {
                if (!members.contains(uuid) && !shouldSkipZoneTitles(uuid)) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null) {
                        onLeaveZone(p);
                    }
                }
            }
            inside.put(id, members);

            if (members.isEmpty()) {
                countdowns.put(id, defaultCountdown());
                continue;
            }

            // Teleport only after "1" was shown for a full second (stored value reached 0).
            if (seconds <= 0) {
                Set<UUID> teleporting = new HashSet<>();
                for (UUID uuid : members) {
                    if (!shouldSkipZoneTitles(uuid)) {
                        teleporting.add(uuid);
                    }
                }
                if (!teleporting.isEmpty()) {
                    teleportZone(zone, teleporting, config);
                    Set<UUID> remaining = new HashSet<>(members);
                    remaining.removeAll(teleporting);
                    inside.put(id, remaining);
                }
                countdowns.put(id, defaultCountdown());
                continue;
            }

            for (UUID uuid : members) {
                if (shouldSkipZoneTitles(uuid)) {
                    continue;
                }
                Player player = Bukkit.getPlayer(uuid);
                if (player == null) {
                    continue;
                }
                updateCountdownIfChanged(player, config, seconds);
            }
            countdowns.put(id, seconds - 1);
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            UUID uuid = online.getUniqueId();
            if (!currentlyInside.contains(uuid) && !shouldSkipZoneTitles(uuid)) {
                fadeOutTitle(online);
            }
        }
    }

    private void onEnterZone(Player player, FileConfiguration config, int seconds) {
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.0f);
        showCountdownEnter(player, config, seconds);
    }

    private void onLeaveZone(Player player) {
        if (shouldSkipZoneTitles(player.getUniqueId())) {
            return;
        }
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 1.0f);
        fadeOutTitle(player);
    }

    private void fadeOutTitle(Player player) {
        UUID uuid = player.getUniqueId();
        if (!showingCountdown.remove(uuid)) {
            return;
        }
        lastDisplayedSecond.remove(uuid);
        Title last = lastCountdownTitle.remove(uuid);
        int fadeOutMs = Math.max(0, plugin.getGuardConfig().getInt("rtp-zone.fade-out-ms", 500));
        if (fadeOutMs <= 0 || last == null) {
            player.clearTitle();
            return;
        }
        player.showTitle(Title.title(
                last.title(),
                last.subtitle(),
                Title.Times.times(Duration.ZERO, Duration.ZERO, Duration.ofMillis(fadeOutMs))));
        long clearTicks = Math.max(1L, (fadeOutMs + 49L) / 50L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!isInsideAnyRtpZone(player) && !shouldSkipZoneTitles(player.getUniqueId())) {
                player.clearTitle();
            }
        }, clearTicks);
    }

    private void forceClearTitle(Player player) {
        UUID uuid = player.getUniqueId();
        showingCountdown.remove(uuid);
        lastDisplayedSecond.remove(uuid);
        lastCountdownTitle.remove(uuid);
        player.clearTitle();
    }

    private void teleportZone(GuardRegion zone, Set<UUID> members, FileConfiguration config) {
        RtpTeleportService rtp = plugin.getRtpTeleportService();
        RtpTargetWorld target = resolveRtpTarget(config);
        java.util.List<Player> players = new java.util.ArrayList<>();

        for (UUID uuid : members) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                continue;
            }
            zoneRtpPending.add(uuid);
            forceClearTitle(player);
            players.add(player);
        }
        if (!players.isEmpty() && rtp != null) {
            rtp.teleportGuardZoneGroup(players, target);
        }
    }

    /** Shown after a guard-zone RTP lands successfully. */
    public void showFightTitle(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        UUID uuid = player.getUniqueId();
        zoneRtpPending.remove(uuid);
        showingCountdown.remove(uuid);
        lastDisplayedSecond.remove(uuid);
        lastCountdownTitle.remove(uuid);
        showingFightTitle.add(uuid);

        FileConfiguration config = plugin.getGuardConfig();
        String fightTitle = config.getString("rtp-zone.title-fight", "&#FF8800&lRTP ZONE");
        String fightSubtitle = config.getString("rtp-zone.subtitle-fight", "&#FFFFFFFight to get loot!");
        int fadeInMs = Math.max(0, config.getInt("rtp-zone.fade-in-ms", 500));
        int fadeOutMs = Math.max(0, config.getInt("rtp-zone.fade-out-ms", 500));
        int staySeconds = Math.max(3, config.getInt("rtp-zone.fight-title-stay-seconds", 6));
        player.showTitle(Title.title(
                TextUtil.parse(fightTitle),
                TextUtil.parse(fightSubtitle),
                Title.Times.times(
                        Duration.ofMillis(fadeInMs),
                        Duration.ofSeconds(staySeconds),
                        Duration.ofMillis(fadeOutMs))));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);

        long protectTicks = staySeconds * 20L + Math.max(1L, (fadeOutMs + 49L) / 50L) + 5L;
        Bukkit.getScheduler().runTaskLater(plugin, () -> showingFightTitle.remove(uuid), protectTicks);
    }

    private RtpTargetWorld resolveRtpTarget(FileConfiguration config) {
        String raw = config.getString("rtp-zone.rtp-target", "overworld");
        if (raw == null || raw.isBlank()) {
            return RtpTargetWorld.OVERWORLD;
        }
        try {
            return RtpTargetWorld.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return RtpTargetWorld.OVERWORLD;
        }
    }

    private void showCountdownEnter(Player player, FileConfiguration config, int seconds) {
        int fadeInMs = Math.max(0, config.getInt("rtp-zone.fade-in-ms", 500));
        int fadeOutMs = Math.max(0, config.getInt("rtp-zone.fade-out-ms", 500));
        Title title = buildCountdownTitle(config, seconds, Title.Times.times(
                Duration.ofMillis(fadeInMs),
                LONG_STAY,
                Duration.ofMillis(fadeOutMs)));
        rememberCountdownTitle(player, title, seconds);
    }

    private void updateCountdownIfChanged(Player player, FileConfiguration config, int seconds) {
        if (shouldSkipZoneTitles(player.getUniqueId())) {
            return;
        }
        Integer last = lastDisplayedSecond.get(player.getUniqueId());
        if (last != null && last == seconds) {
            return;
        }
        Title title = buildCountdownTitle(config, seconds, STATIC_UPDATE_TIMES);
        rememberCountdownTitle(player, title, seconds);
    }

    private void rememberCountdownTitle(Player player, Title title, int seconds) {
        player.showTitle(title);
        UUID uuid = player.getUniqueId();
        showingCountdown.add(uuid);
        lastCountdownTitle.put(uuid, title);
        lastDisplayedSecond.put(uuid, seconds);
    }

    private Title buildCountdownTitle(FileConfiguration config, int seconds, Title.Times times) {
        String title = config.getString("rtp-zone.title-enter", "&#FF8800&lRTP ZONE");
        String subtitle = config.getString("rtp-zone.subtitle-countdown", "&#FFFFFFTeleporting in &#FF8800{seconds}")
                .replace("{seconds}", String.valueOf(Math.max(0, seconds)));
        return Title.title(TextUtil.parse(title), TextUtil.parse(subtitle), times);
    }

    public int getCountdown(String zoneId) {
        return countdowns.getOrDefault(zoneId.toLowerCase(), -1);
    }

    public int getCountdownForPlayer(Player player) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return -1;
        }
        for (GuardRegion zone : guard.rtpZones()) {
            if (!isActiveRtpZone(zone)) {
                continue;
            }
            if (zone.contains(player.getLocation())) {
                return countdowns.getOrDefault(zone.id().toLowerCase(), defaultCountdown());
            }
        }
        return -1;
    }

    public String getZoneId(Player player) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return null;
        }
        for (GuardRegion zone : guard.rtpZones()) {
            if (!isActiveRtpZone(zone)) {
                continue;
            }
            if (zone.contains(player.getLocation())) {
                return zone.id();
            }
        }
        return null;
    }

    private int defaultCountdown() {
        return Math.max(5, plugin.getGuardConfig().getInt("rtp-zone.countdown-seconds", 30));
    }
}
