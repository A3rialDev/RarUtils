package net.rarsmp.rarutils.crossserver;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class ServerStatusMonitorService {

    private static final String DISMISS_COMMAND = "/rarutilsdismissstatus";
    private static final long POLL_INTERVAL_TICKS = 40L;
    private static final long ALIVE_THRESHOLD_MS = TimeUnit.SECONDS.toMillis(75);

    private static final String STATUS_CHANNEL = "rarutils:status";
    private static final String FIELD_SEP = "\u001f";

    private final RarUtils plugin;
    private final Map<String, Boolean> knownAlive = new HashMap<>();
    private final Map<String, Boolean> lastAnnounced = new HashMap<>();
    private final Map<UUID, BossBar> activeBars = new ConcurrentHashMap<>();
    private boolean initialized;
    private boolean redisMode;
    private int pollTaskId = -1;

    public ServerStatusMonitorService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!isEnabled()) {
            return;
        }
        redisMode = useRedis();
        if (redisMode) {
            subscribeRedis();
            announceLocalStatus(true);
        }
        pollTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::poll, POLL_INTERVAL_TICKS, POLL_INTERVAL_TICKS);
    }

    public void shutdown() {
        CrossServerLimboService limbo = plugin.getCrossServerLimboService();
        if (limbo != null && limbo.isConfigured()) {
            limbo.evacuateLocalPlayers(limbo.isRestarting());
        }
        if (redisMode) {
            announceLocalStatus(false);
        }
        stopQuietly();
    }

    private void stopQuietly() {
        if (pollTaskId != -1) {
            Bukkit.getScheduler().cancelTask(pollTaskId);
            pollTaskId = -1;
        }
        for (BossBar bar : activeBars.values()) {
            bar.removeAll();
        }
        activeBars.clear();
        knownAlive.clear();
        lastAnnounced.clear();
        initialized = false;
        redisMode = false;
    }

    public void reload() {
        stopQuietly();
        start();
    }

    public void dismiss(Player player) {
        BossBar bar = activeBars.remove(player.getUniqueId());
        if (bar != null) {
            bar.removePlayer(player);
            if (bar.getPlayers().isEmpty()) {
                bar.setVisible(false);
            }
        }
    }

    private void announceLocalStatus(boolean online) {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null) {
            return;
        }
        String serverId = crossServer.currentServerName();
        if (serverId == null || serverId.isBlank()) {
            return;
        }
        if (online) {
            CrossServerLimboService limbo = plugin.getCrossServerLimboService();
            if (limbo != null) {
                limbo.onServerCameOnline(serverId);
            }
        }
        publishRedisStatus(serverId, crossServer.resolveDisplayName(serverId), online);
    }

    private void poll() {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer == null || !crossServer.getRepository().isConnected()) {
            return;
        }

        String localServer = crossServer.currentServerName();

        crossServer.getRepository().listServers().thenAccept(states ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Map<String, Boolean> current = new HashMap<>();
                    for (CrossServerRepository.ServerState state : states) {
                        if (state.serverId() == null || state.serverId().isBlank()) {
                            continue;
                        }
                        if (localServer != null && localServer.equalsIgnoreCase(state.serverId())) {
                            continue;
                        }
                        boolean alive = state.isAlive(ALIVE_THRESHOLD_MS);
                        current.put(state.serverId(), alive);

                        Boolean previous = knownAlive.get(state.serverId());
                        if (initialized && previous != null && previous != alive) {
                            notifyStatusChange(state.serverId(), crossServer.resolveDisplayName(state.serverId()), alive);
                        }
                    }

                    knownAlive.clear();
                    knownAlive.putAll(current);
                    initialized = true;
                }));
    }

    private void notifyStatusChange(String serverId, String displayName, boolean online) {
        if (redisMode) {
            publishRedisStatus(serverId, displayName, online);
            return;
        }
        deliverStatusAlert(serverId, displayName, online);
    }

    private void deliverStatusAlert(String serverId, String displayName, boolean online) {
        CrossServerService crossServer = plugin.getCrossServerService();
        if (crossServer != null && crossServer.currentServerName() != null
                && crossServer.currentServerName().equalsIgnoreCase(serverId)) {
            return;
        }
        Boolean previous = lastAnnounced.put(serverId.toLowerCase(), online);
        if (previous != null && previous == online) {
            return;
        }
        if (online) {
            CrossServerLimboService limbo = plugin.getCrossServerLimboService();
            if (limbo != null) {
                limbo.onServerCameOnline(serverId);
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!shouldReceiveStatusAlert(player)) {
                continue;
            }
            sendNotification(player, displayName, online);
        }
    }

    private boolean shouldReceiveStatusAlert(Player player) {
        if (!canNotify(player)) {
            return false;
        }
        if (player.isOp()
                || player.hasPermission("rarutils.crossserver.status-notify")
                || player.hasPermission("rarutils.devsettings")) {
            return true;
        }
        return plugin.getDevSettingsService().isEnabled(player, "server-status-alerts");
    }

    private void sendNotification(Player player, String displayName, boolean online) {
        FileConfiguration config = plugin.getCrossServerStatusConfig();
        String messageKey = online ? "online" : "offline";
        MessageUtil.sendFeature(player, config, messageKey, "{server}", displayName);
        player.sendMessage(buildDismissButton());

        String bossFormat = online
                ? config.getString("bossbar.online", "&#55FF55{server} &#55FF55came back online")
                : config.getString("bossbar.offline", "&#FF5555{server} &#FF5555went offline");
        showBossBar(player, bossFormat.replace("{server}", displayName), online ? BarColor.GREEN : BarColor.RED);

        Sound sound = Sound.BLOCK_NOTE_BLOCK_PLING;
        float pitch = online ? 1.4f : 0.6f;
        player.playSound(player.getLocation(), sound, 1.0f, pitch);
    }

    private Component buildDismissButton() {
        return TextUtil.parse(" &8[&c✕ Dismiss&8]")
                .clickEvent(ClickEvent.runCommand(DISMISS_COMMAND))
                .hoverEvent(HoverEvent.showText(TextUtil.parse("&7Click to hide this alert")))
                .decoration(TextDecoration.ITALIC, false);
    }

    private void showBossBar(Player player, String format, BarColor color) {
        String title = LegacyComponentSerializer.legacySection().serialize(TextUtil.parse(format));
        dismiss(player);

        BossBar bar = Bukkit.createBossBar(title, color, BarStyle.SOLID);
        bar.setProgress(1.0);
        bar.addPlayer(player);
        bar.setVisible(true);
        activeBars.put(player.getUniqueId(), bar);
    }

    private boolean canNotify(Player player) {
        if (player.isOp()) {
            return true;
        }
        return player.hasPermission("rarutils.devsettings")
                || player.hasPermission("rarutils.reload")
                || player.hasPermission("rarutils.crossserver.join-notify")
                || player.hasPermission("rarutils.crossserver.status-notify");
    }

    private boolean isEnabled() {
        CrossServerService crossServer = plugin.getCrossServerService();
        return crossServer != null && crossServer.isCrossServerConfigured();
    }

    private boolean useRedis() {
        RedisService redis = plugin.getRedisService();
        return redis != null && redis.isConnected();
    }

    private void subscribeRedis() {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return;
        }
        redis.subscribe(STATUS_CHANNEL, payload -> Bukkit.getScheduler().runTask(plugin, () -> {
            String[] parts = payload.split(FIELD_SEP, 3);
            if (parts.length < 3) {
                return;
            }
            boolean online = Boolean.parseBoolean(parts[1]);
            deliverStatusAlert(parts[0], parts[2], online);
        }));
    }

    private void publishRedisStatus(String serverId, String displayName, boolean online) {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()) {
            return;
        }
        redis.publish(STATUS_CHANNEL, serverId + FIELD_SEP + online + FIELD_SEP + displayName);
    }
}
