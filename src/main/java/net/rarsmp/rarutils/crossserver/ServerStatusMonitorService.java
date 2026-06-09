package net.rarsmp.rarutils.crossserver;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class ServerStatusMonitorService {

    private static final String DISMISS_COMMAND = "/rarutilsdismissstatus";
    private static final String PREFIX = "&#ff8800&lNETWORK &#888888▶";
    private static final long POLL_INTERVAL_TICKS = 600L;
    private static final long ALIVE_THRESHOLD_MS = TimeUnit.MINUTES.toMillis(2);

    private static final String MSG_OFFLINE = "{prefix} &#FF5555{server} &#FF5555went offline";
    private static final String MSG_ONLINE = "{prefix} &#55FF55{server} &#55FF55came back online";
    private static final String BOSSBAR_OFFLINE = "&#FF5555{server} &#FF5555went offline";
    private static final String BOSSBAR_ONLINE = "&#55FF55{server} &#55FF55came back online";

    private final RarUtils plugin;
    private final Map<String, Boolean> knownAlive = new HashMap<>();
    private final Map<UUID, BossBar> activeBars = new ConcurrentHashMap<>();
    private boolean initialized;
    private int pollTaskId = -1;

    public ServerStatusMonitorService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!isEnabled()) {
            return;
        }
        pollTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::poll, POLL_INTERVAL_TICKS, POLL_INTERVAL_TICKS);
    }

    public void shutdown() {
        if (pollTaskId != -1) {
            Bukkit.getScheduler().cancelTask(pollTaskId);
            pollTaskId = -1;
        }
        for (BossBar bar : activeBars.values()) {
            bar.removeAll();
        }
        activeBars.clear();
        knownAlive.clear();
        initialized = false;
    }

    public void reload() {
        shutdown();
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
                            notifyStatusChange(crossServer.resolveDisplayName(state.serverId()), alive);
                        }
                    }

                    knownAlive.clear();
                    knownAlive.putAll(current);
                    initialized = true;
                }));
    }

    private void notifyStatusChange(String displayName, boolean online) {
        boolean playDatabaseSound = isDatabaseOnlyMonitoring();

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!canNotify(player)) {
                continue;
            }
            if (!plugin.getDevSettingsService().isEnabled(player, "server-status-alerts")) {
                continue;
            }
            sendNotification(player, displayName, online, playDatabaseSound);
        }
    }

    private void sendNotification(Player player, String displayName, boolean online, boolean playDatabaseSound) {
        String body = (online ? MSG_ONLINE : MSG_OFFLINE).replace("{server}", displayName);
        MessageUtil.sendPrefixed(player, PREFIX, body, MessageDelivery.CHAT);
        player.sendMessage(buildDismissButton());

        String bossFormat = online ? BOSSBAR_ONLINE : BOSSBAR_OFFLINE;
        showBossBar(player, bossFormat.replace("{server}", displayName), online ? BarColor.GREEN : BarColor.RED);

        if (playDatabaseSound) {
            Sound sound = online ? Sound.BLOCK_NOTE_BLOCK_BELL : Sound.BLOCK_NOTE_BLOCK_BASS;
            float pitch = online ? 1.2f : 0.5f;
            player.playSound(player.getLocation(), sound, 1.0f, pitch);
        }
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

    private boolean isDatabaseOnlyMonitoring() {
        String type = plugin.getDatabaseService().getConfig().getString("TYPE", "SQLITE");
        return type != null && type.equalsIgnoreCase("SQLITE");
    }

    private boolean isEnabled() {
        CrossServerService crossServer = plugin.getCrossServerService();
        return crossServer != null && crossServer.isCrossServerConfigured();
    }
}
