package net.rarsmp.rarutils.tab;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crossserver.CrossServerRepository;
import net.rarsmp.rarutils.service.RedisService;
import net.rarsmp.rarutils.service.VanishService;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cross-server tablist: every server publishes its online players to Redis;
 * remote players are injected into each client's tablist as packet-level
 * entries (PacketEvents). Also re-sends SURVIVAL as the displayed gamemode of
 * spectators so they keep rendering normally for everyone else.
 */
final class GlobalTabListService {

    private static final String KEY_PREFIX = "rarutils:tab:players:";
    private static final char FIELD_SEP = '';
    private static final String ENTRY_SEP = "";

    private record RemoteEntry(UUID uuid, String name, int ping) {
    }

    private final RarUtils plugin;
    private final TabService tab;
    private final Map<UUID, RemoteEntry> displayed = new ConcurrentHashMap<>();
    private volatile Map<UUID, RemoteEntry> latestRemote = Map.of();
    private String remoteFormat = "&7{name}";
    private boolean preventSpectatorEffect = true;
    private int taskId = -1;

    GlobalTabListService(RarUtils plugin, TabService tab) {
        this.plugin = plugin;
        this.tab = tab;
    }

    void start() {
        long intervalTicks = Math.max(20L, plugin.getConfig().getLong("tab.global-list-ticks", 40L));
        taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, this::tick, 40L, intervalTicks);
    }

    void reload(FileConfiguration config) {
        remoteFormat = config.getString("global-playerlist.remote-format", "&7{name}");
        preventSpectatorEffect = config.getBoolean("global-playerlist.prevent-spectator-effect", true);
    }

    void shutdown() {
        if (taskId != -1) {
            Bukkit.getScheduler().cancelTask(taskId);
            taskId = -1;
        }
        List<UUID> shown = new ArrayList<>(displayed.keySet());
        if (!shown.isEmpty()) {
            WrapperPlayServerPlayerInfoRemove remove = new WrapperPlayServerPlayerInfoRemove(shown);
            for (Player player : Bukkit.getOnlinePlayers()) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(player, remove);
            }
        }
        displayed.clear();
    }

    int networkOnlineCount() {
        return Bukkit.getOnlinePlayers().size() + displayed.size();
    }

    void handleJoin(Player player) {
        // A player switching servers may still be cached as a remote entry —
        // never send them a fake copy of themselves.
        displayed.remove(player.getUniqueId());
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> entries = new ArrayList<>();
        for (RemoteEntry entry : displayed.values()) {
            entries.add(toInfo(entry));
        }
        if (!entries.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, addWrapper(entries));
        }
    }

    void handleQuit(Player player) {
        // Real entries are removed by the server; nothing to do for fakes.
    }

    private void tick() {
        applyRemoteDiff();
        if (preventSpectatorEffect) {
            spoofSpectators();
        }
        publishAndFetchAsync();
    }

    private void publishAndFetchAsync() {
        RedisService redis = plugin.getRedisService();
        if (redis == null || !redis.isConnected()
                || plugin.getCrossServerService() == null
                || !plugin.getCrossServerService().isCrossServerConfigured()) {
            return;
        }
        String self = plugin.getCrossServerService().currentServerName();
        VanishService vanish = plugin.getVanishService();
        StringBuilder payload = new StringBuilder();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (vanish != null && vanish.isVanished(player)) {
                continue;
            }
            if (plugin.getSpectatorHideService() != null && plugin.getSpectatorHideService().isHidden(player)) {
                continue;
            }
            if (payload.length() > 0) {
                payload.append(ENTRY_SEP);
            }
            payload.append(player.getUniqueId()).append(FIELD_SEP)
                    .append(player.getName()).append(FIELD_SEP)
                    .append(player.getPing());
        }
        String localPayload = payload.toString();

        plugin.getCrossServerService().getRepository().listServers().thenAccept(servers ->
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                    redis.setEx(KEY_PREFIX + self.toLowerCase(java.util.Locale.ROOT), 15L, localPayload);
                    Map<UUID, RemoteEntry> remote = new HashMap<>();
                    for (CrossServerRepository.ServerState server : servers) {
                        if (server.serverId().equalsIgnoreCase(self) || !server.isAlive(20_000L)) {
                            continue;
                        }
                        String raw = redis.get(KEY_PREFIX + server.serverId().toLowerCase(java.util.Locale.ROOT));
                        if (raw == null || raw.isBlank()) {
                            continue;
                        }
                        for (String entry : raw.split(ENTRY_SEP)) {
                            String[] parts = entry.split(String.valueOf(FIELD_SEP), -1);
                            if (parts.length < 3) {
                                continue;
                            }
                            try {
                                remote.put(UUID.fromString(parts[0]),
                                        new RemoteEntry(UUID.fromString(parts[0]), parts[1],
                                                Integer.parseInt(parts[2])));
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                    latestRemote = remote;
                }));
    }

    private void applyRemoteDiff() {
        Map<UUID, RemoteEntry> target = new HashMap<>(latestRemote);
        // Never fake someone who is actually on this server.
        for (Player player : Bukkit.getOnlinePlayers()) {
            target.remove(player.getUniqueId());
        }

        List<UUID> toRemove = new ArrayList<>();
        java.util.Iterator<UUID> shownIt = displayed.keySet().iterator();
        while (shownIt.hasNext()) {
            UUID shown = shownIt.next();
            if (target.containsKey(shown)) {
                continue;
            }
            if (Bukkit.getPlayer(shown) != null) {
                // The player transferred HERE: their real tab entry replaced the
                // fake one — sending PlayerInfoRemove now would wipe the real
                // entry and leave them invisible in tab until rejoin.
                shownIt.remove();
                continue;
            }
            toRemove.add(shown);
        }
        List<WrapperPlayServerPlayerInfoUpdate.PlayerInfo> toAdd = new ArrayList<>();
        for (Map.Entry<UUID, RemoteEntry> entry : target.entrySet()) {
            if (!displayed.containsKey(entry.getKey())) {
                toAdd.add(toInfo(entry.getValue()));
            }
        }
        if (!toRemove.isEmpty()) {
            WrapperPlayServerPlayerInfoRemove remove = new WrapperPlayServerPlayerInfoRemove(toRemove);
            for (Player player : Bukkit.getOnlinePlayers()) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(player, remove);
            }
            toRemove.forEach(displayed::remove);
        }
        if (!toAdd.isEmpty()) {
            WrapperPlayServerPlayerInfoUpdate add = addWrapper(toAdd);
            for (Player player : Bukkit.getOnlinePlayers()) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(player, add);
            }
        }
        for (Map.Entry<UUID, RemoteEntry> entry : target.entrySet()) {
            displayed.put(entry.getKey(), entry.getValue());
        }
    }

    private WrapperPlayServerPlayerInfoUpdate.PlayerInfo toInfo(RemoteEntry entry) {
        Component displayName = TabText.parse(remoteFormat.replace("{name}", entry.name()));
        return new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                new UserProfile(entry.uuid(), entry.name()),
                true,
                entry.ping(),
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

    /** Show spectators as SURVIVAL to everyone else so they render normally. */
    private void spoofSpectators() {
        List<Player> spectators = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR
                    && (plugin.getSpectatorHideService() == null || !plugin.getSpectatorHideService().isHidden(player))) {
                spectators.add(player);
            }
        }
        if (spectators.isEmpty()) {
            return;
        }
        for (Player spectator : spectators) {
            WrapperPlayServerPlayerInfoUpdate.PlayerInfo info = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                    new UserProfile(spectator.getUniqueId(), spectator.getName()),
                    true,
                    spectator.getPing(),
                    GameMode.SURVIVAL,
                    null,
                    null);
            WrapperPlayServerPlayerInfoUpdate wrapper = new WrapperPlayServerPlayerInfoUpdate(
                    EnumSet.of(WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_GAME_MODE), info);
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.equals(spectator)) {
                    PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, wrapper);
                }
            }
        }
    }
}
