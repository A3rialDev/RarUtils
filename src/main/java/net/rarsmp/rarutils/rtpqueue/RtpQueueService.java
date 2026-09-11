package net.rarsmp.rarutils.rtpqueue;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.JoinCooldown;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RtpQueueService {

    private final RarUtils plugin;
    private final Map<String, List<UUID>> queues = new HashMap<>();
    private final Map<UUID, RtpQueueTarget> queuedTargets = new ConcurrentHashMap<>();
    private final Map<UUID, ActiveRtpQueueMatch> active = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> waitingTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> queueJoinTimeMs = new ConcurrentHashMap<>();
    private final JoinCooldown queueJoinCooldown;

    public RtpQueueService(RarUtils plugin) {
        this.plugin = plugin;
        long cooldownSeconds = plugin.getRtpQueueConfig().getLong("settings.queue-join-cooldown-seconds", 3L);
        this.queueJoinCooldown = new JoinCooldown(cooldownSeconds);
    }

    public void shutdown() {
        synchronized (queues) {
            queues.clear();
        }
        waitingTasks.values().forEach(BukkitTask::cancel);
        waitingTasks.clear();
        queuedTargets.clear();
        queueJoinTimeMs.clear();
        active.clear();
    }

    public boolean isInMatch(UUID playerId) {
        return active.containsKey(playerId);
    }

    public boolean isQueued(UUID playerId) {
        return queuedTargets.containsKey(playerId);
    }

    public RtpQueueTarget queuedTarget(UUID playerId) {
        return queuedTargets.get(playerId);
    }

    public boolean isQueuedForWorld(UUID playerId, RtpTargetWorld world) {
        RtpQueueTarget queued = queuedTargets.get(playerId);
        return queued != null && queued.world() == world;
    }

    public int countQueuedForWorld(RtpTargetWorld world) {
        int count = 0;
        for (RtpQueueTarget target : queuedTargets.values()) {
            if (target.world() == world) {
                count++;
            }
        }
        return count;
    }

    public int queuePosition(UUID playerId) {
        RtpQueueTarget target = queuedTargets.get(playerId);
        if (target == null) {
            return 0;
        }
        synchronized (queues) {
            List<UUID> bucket = queues.get(target.queueKey());
            if (bucket == null || bucket.isEmpty()) {
                return 1;
            }
            int index = bucket.indexOf(playerId);
            return index >= 0 ? index + 1 : bucket.size();
        }
    }

    public boolean joinQueue(Player player, RtpQueueTarget target) {
        UUID uuid = player.getUniqueId();
        FileConfiguration config = plugin.getRtpQueueConfig();

        if (isInMatch(uuid)) {
            // Re-queueing voids the current match instead of erroring, but not
            // while combat-tagged — that would be a free escape from the fight.
            if (plugin.getCombatService() != null
                    && plugin.getCombatService().isInCombat(player)
                    && !plugin.getCombatService().canBypassCombat(player)) {
                MessageUtil.sendFeature(player, config, "requeue-in-combat");
                return false;
            }
            ActiveRtpQueueMatch match = active.remove(uuid);
            if (match != null) {
                UUID leftOpponentId = match.opponent(uuid);
                active.remove(leftOpponentId);
                Player leftOpponent = Bukkit.getPlayer(leftOpponentId);
                if (leftOpponent != null && leftOpponent.isOnline()) {
                    MessageUtil.sendFeature(leftOpponent, config, "opponent-requeued",
                            "{player}", player.getName());
                }
            }
            MessageUtil.sendFeature(player, config, "requeue-left-match");
        }
        if (isQueued(uuid)) {
            MessageUtil.sendFeature(player, config, "already-queued");
            return false;
        }
        if (plugin.getDuelService() != null && plugin.getDuelService().isInDuel(uuid)) {
            MessageUtil.sendFeature(player, config, "in-duel");
            return false;
        }
        if (plugin.getDuelService() != null && plugin.getDuelService().isQueued(uuid)) {
            MessageUtil.sendFeature(player, config, "already-in-queue");
            return false;
        }
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, config, "busy");
            return false;
        }
        if (target.world() == RtpTargetWorld.SPAWN) {
            MessageUtil.sendFeature(player, config, "invalid-world");
            return false;
        }
        if (!plugin.getRtpWorldToggleService().isEnabled(target.world())) {
            MessageUtil.sendFeature(player, config, "world-closed", "{world}", target.world().prettyName());
            return false;
        }
        if (!queueJoinCooldown.tryAcquire(player)) {
            MessageUtil.sendFeature(player, config, "join-cooldown",
                    "{time}", String.valueOf(queueJoinCooldown.remainingSeconds(player)));
            return false;
        }

        UUID opponentId = null;
        boolean startedQueue = false;
        String key = target.queueKey();
        synchronized (queues) {
            List<UUID> bucket = queues.computeIfAbsent(key, ignored -> new ArrayList<>());
            if (!bucket.isEmpty()) {
                opponentId = bucket.remove(0);
                if (bucket.isEmpty()) {
                    queues.remove(key);
                }
            } else {
                bucket.add(uuid);
                startedQueue = true;
            }
        }

        if (opponentId == null) {
            queuedTargets.put(uuid, target);
            queueJoinTimeMs.put(uuid, System.currentTimeMillis());
            startWaitingDisplay(player, target);
            SoundUtil.play(player, config, "ding");
            if (startedQueue) {
                broadcastStarted(player, target);
            }
            return true;
        }

        Player opponent = Bukkit.getPlayer(opponentId);
        if (opponent == null || !opponent.isOnline() || isInMatch(opponentId)) {
            synchronized (queues) {
                List<UUID> bucket = queues.computeIfAbsent(key, ignored -> new ArrayList<>());
                bucket.add(0, uuid);
            }
            queuedTargets.put(uuid, target);
            queueJoinTimeMs.put(uuid, System.currentTimeMillis());
            startWaitingDisplay(player, target);
            SoundUtil.play(player, config, "ding");
            return true;
        }

        queuedTargets.remove(opponentId);
        stopWaitingDisplay(opponent);
        stopWaitingDisplay(player);

        MessageUtil.sendFeature(player, config, "queue-match", "{player}", opponent.getName(), "{world}", target.displayName());
        MessageUtil.sendFeature(opponent, config, "queue-match", "{player}", player.getName(), "{world}", target.displayName());
        beginMatch(opponent, player, target);
        return true;
    }

    public boolean leaveQueue(Player player) {
        UUID uuid = player.getUniqueId();
        RtpQueueTarget target = queuedTargets.remove(uuid);
        if (target == null) {
            MessageUtil.sendFeature(player, plugin.getRtpQueueConfig(), "not-queued");
            return false;
        }
        queueJoinTimeMs.remove(uuid);
        synchronized (queues) {
            List<UUID> bucket = queues.get(target.queueKey());
            if (bucket != null) {
                bucket.remove(uuid);
                if (bucket.isEmpty()) {
                    queues.remove(target.queueKey());
                }
            }
        }
        stopWaitingDisplay(player);
        MessageUtil.sendFeature(player, plugin.getRtpQueueConfig(), "queue-left");
        return true;
    }

    public void handleDeath(Player loser) {
        ActiveRtpQueueMatch match = active.remove(loser.getUniqueId());
        if (match == null) {
            return;
        }
        active.remove(match.opponent(loser.getUniqueId()));
    }

    public void handleQuit(Player quitter) {
        if (plugin.getRtpTeleportService() != null) {
            plugin.getRtpTeleportService().cancelRtpQueueSkyDrop(quitter);
        }
        ActiveRtpQueueMatch match = active.remove(quitter.getUniqueId());
        if (match != null) {
            active.remove(match.opponent(quitter.getUniqueId()));
        }
        RtpQueueTarget target = queuedTargets.remove(quitter.getUniqueId());
        queueJoinTimeMs.remove(quitter.getUniqueId());
        if (target != null) {
            synchronized (queues) {
                List<UUID> bucket = queues.get(target.queueKey());
                if (bucket != null) {
                    bucket.remove(quitter.getUniqueId());
                    if (bucket.isEmpty()) {
                        queues.remove(target.queueKey());
                    }
                }
            }
            stopWaitingDisplay(quitter);
        }
    }

    private void clearQueueActionbar(Player player) {
        if (player != null && player.isOnline()) {
            player.sendActionBar(TextUtil.parse(""));
        }
    }

    private void startWaitingDisplay(Player player, RtpQueueTarget target) {
        stopWaitingDisplay(player);
        FileConfiguration config = plugin.getRtpQueueConfig();
        Runnable refresh = () -> {
            if (!isQueued(player.getUniqueId())) {
                stopWaitingDisplay(player);
                return;
            }
            long joinedAt = queueJoinTimeMs.getOrDefault(player.getUniqueId(), System.currentTimeMillis());
            long elapsedSeconds = Math.max(0L, (System.currentTimeMillis() - joinedAt) / 1000L);
            String waitTime = formatQueueWaitTime(elapsedSeconds);
            String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
            String accent = config.getString("accent", "&#FF6B22");
            String leaveHint = config.getString("messages.leave-hint", "&7(/rtpqueue leave)");
            String template = config.getString("messages.queue-waiting.message",
                    "{prefix} {accent}{wait_time} &f for duel {leave_hint}");
            String body = template
                    .replace("{prefix}", prefix)
                    .replace("{accent}", accent)
                    .replace("{wait_time}", waitTime)
                    .replace("{leave_hint}", leaveHint);
            player.sendActionBar(TextUtil.parse(body));
        };
        refresh.run();
        waitingTasks.put(player.getUniqueId(),
                Bukkit.getScheduler().runTaskTimer(plugin, refresh, 20L, 20L));
    }

    private void stopWaitingDisplay(Player player) {
        if (player == null) {
            return;
        }
        queueJoinTimeMs.remove(player.getUniqueId());
        BukkitTask task = waitingTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
        clearQueueActionbar(player);
    }

    private static String formatQueueWaitTime(long elapsedSeconds) {
        if (elapsedSeconds < 60L) {
            return "< 1 min";
        }
        if (elapsedSeconds == 60L) {
            return "1 min";
        }
        return "> 1 min";
    }

    private void beginMatch(Player one, Player two, RtpQueueTarget target) {
        if (plugin.getRtpTeleportService() == null) {
            return;
        }

        ActiveRtpQueueMatch match = new ActiveRtpQueueMatch(one.getUniqueId(), two.getUniqueId());
        active.put(one.getUniqueId(), match);
        active.put(two.getUniqueId(), match);

        plugin.getRtpTeleportService().runRtpQueueMatchCountdown(one, two, () ->
                plugin.getRtpTeleportService().teleportRtpQueuePair(
                        one, two, target.world(), target.regionKey(),
                        () -> {
                            plugin.getRtpTeleportService().showRtpQueueFightTitle(one);
                            plugin.getRtpTeleportService().showRtpQueueFightTitle(two);
                            FileConfiguration duelConfig = plugin.getDuelConfig();
                            if (duelConfig == null) {
                                return;
                            }
                            SoundUtil.play(one, duelConfig, "start");
                            SoundUtil.play(two, duelConfig, "start");
                        }));
    }

    private void broadcastStarted(Player host, RtpQueueTarget target) {
        FileConfiguration config = plugin.getRtpQueueConfig();
        String accent = config.getString("accent", "&#FF6B22");
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        String template = config.getString("messages.queue-started-broadcast.message",
                "{prefix} {accent}{player} &fstarted an {accent}RTP Queue &fin {accent}{world}&f! &fUse {accent}/rtpqueue &fto join.");
        String message = template
                .replace("{prefix}", prefix)
                .replace("{accent}", accent)
                .replace("{player}", host.getName())
                .replace("{world}", target.displayName());
        Bukkit.broadcast(TextUtil.parse(message));
    }
}
