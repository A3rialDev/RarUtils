package net.rarsmp.rarutils.duel;

import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.JoinCooldown;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelService {

    private final RarUtils plugin;
    private final DuelChatService chatService;
    private final Map<UUID, DuelRequest> incoming = new ConcurrentHashMap<>();
    private final Map<UUID, DuelRequest> outgoing = new ConcurrentHashMap<>();
    private final Map<UUID, ActiveDuel> active = new ConcurrentHashMap<>();
    private final List<UUID> queue = new ArrayList<>();
    private final Map<UUID, Long> queueJoinedAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> queueMusicLastPlayed = new ConcurrentHashMap<>();
    private final Set<UUID> countdownFrozen = ConcurrentHashMap.newKeySet();
    private final Map<UUID, BukkitTask> fightTimers = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> replayTasks = new ConcurrentHashMap<>();
    private BukkitTask queueTask;
    private BukkitTask oddsTask;
    private final JoinCooldown queueJoinCooldown;

    public DuelService(RarUtils plugin, DuelChatService chatService) {
        this.plugin = plugin;
        this.chatService = chatService;
        long cooldownSeconds = plugin.getDuelConfig().getLong("settings.queue-join-cooldown-seconds", 3L);
        this.queueJoinCooldown = new JoinCooldown(cooldownSeconds);
    }

    public void shutdown() {
        if (queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }
        if (oddsTask != null) {
            oddsTask.cancel();
            oddsTask = null;
        }
        fightTimers.values().forEach(BukkitTask::cancel);
        fightTimers.clear();
        replayTasks.values().forEach(BukkitTask::cancel);
        replayTasks.clear();
        for (UUID playerId : new ArrayList<>(queueJoinedAt.keySet())) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                stopQueueEffects(player);
            }
        }
        queueJoinedAt.clear();
        queueMusicLastPlayed.clear();
        synchronized (queue) {
            queue.clear();
        }
        countdownFrozen.clear();
    }

    public DuelChatService chatService() {
        return chatService;
    }

    public boolean isInDuel(UUID playerId) {
        return active.containsKey(playerId);
    }

    public boolean isQueued(UUID playerId) {
        synchronized (queue) {
            return queue.contains(playerId);
        }
    }

    public boolean isCountdownFrozen(UUID playerId) {
        return countdownFrozen.contains(playerId);
    }

    public int queueSize() {
        synchronized (queue) {
            return queue.size();
        }
    }

    public int queuePosition(UUID playerId) {
        synchronized (queue) {
            int index = queue.indexOf(playerId);
            return index < 0 ? -1 : index + 1;
        }
    }

    public List<String> queuedPlayerNames() {
        synchronized (queue) {
            List<String> names = new ArrayList<>();
            for (UUID playerId : queue) {
                Player online = Bukkit.getPlayer(playerId);
                names.add(online != null && online.getName() != null ? online.getName() : "Unknown");
            }
            return names;
        }
    }

    public Optional<DuelArena> displayArena() {
        DuelArenaService arenas = plugin.getDuelArenaService();
        if (arenas == null) {
            return Optional.empty();
        }
        return arenas.randomArena();
    }

    public boolean joinQueue(Player player) {
        UUID uuid = player.getUniqueId();
        if (isInDuel(uuid)) {
            duelFail(player, "in-duel");
            return false;
        }
        if (isQueued(uuid)) {
            duelFail(player, "already-queued");
            return false;
        }
        if (plugin.getRtpQueueService() != null
                && (plugin.getRtpQueueService().isQueued(uuid) || plugin.getRtpQueueService().isInMatch(uuid))) {
            duelFail(player, "already-in-queue");
            return false;
        }
        if (outgoing.containsKey(uuid) || incoming.containsKey(uuid)) {
            duelFail(player, "busy-request");
            return false;
        }
        if (!queueJoinCooldown.tryAcquire(player)) {
            duelFail(player, "join-cooldown", "{time}", String.valueOf(queueJoinCooldown.remainingSeconds(player)));
            return false;
        }

        UUID opponentId = null;
        synchronized (queue) {
            if (!queue.isEmpty()) {
                opponentId = queue.remove(0);
            } else {
                queue.add(uuid);
            }
        }

        if (opponentId == null) {
            startQueueEffects(player);
            return true;
        }

        Player opponent = Bukkit.getPlayer(opponentId);
        if (opponent == null || !opponent.isOnline() || isInDuel(opponentId)) {
            synchronized (queue) {
                if (!queue.contains(uuid)) {
                    queue.add(0, uuid);
                }
            }
            startQueueEffects(player);
            return true;
        }

        stopQueueEffects(opponent);
        beginDuel(opponent, player);
        return true;
    }

    public boolean leaveQueue(Player player) {
        UUID uuid = player.getUniqueId();
        synchronized (queue) {
            if (!queue.remove(uuid)) {
                duelFail(player, "not-queued");
                return false;
            }
        }
        stopQueueEffects(player);
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), "queue-left");
        return true;
    }

    public Optional<DuelRequest> incoming(UUID targetId) {
        DuelRequest request = incoming.get(targetId);
        if (request == null) {
            return Optional.empty();
        }
        if (isExpired(request)) {
            clearRequest(request);
            return Optional.empty();
        }
        return Optional.of(request);
    }

    public Optional<DuelRequest> outgoing(UUID challengerId) {
        DuelRequest request = outgoing.get(challengerId);
        if (request == null) {
            return Optional.empty();
        }
        if (isExpired(request)) {
            clearRequest(request);
            return Optional.empty();
        }
        return Optional.of(request);
    }

    public boolean challenge(Player challenger, Player target) {
        UUID challengerId = challenger.getUniqueId();
        UUID targetId = target.getUniqueId();

        if (challengerId.equals(targetId)) {
            duelFail(challenger, "self");
            return false;
        }
        if (isInDuel(challengerId) || isInDuel(targetId)) {
            duelFail(challenger, isInDuel(challengerId) ? "in-duel" : "target-in-duel");
            return false;
        }
        if (outgoing.containsKey(challengerId)) {
            duelFail(challenger, "already-challenged");
            return false;
        }
        if (incoming.containsKey(targetId)) {
            duelFail(challenger, "already-pending");
            return false;
        }

        DuelRequest request = new DuelRequest(
                challengerId, challenger.getName(), targetId, target.getName(), 0, System.currentTimeMillis());
        incoming.put(targetId, request);
        outgoing.put(challengerId, request);

        MessageUtil.sendFeature(challenger, plugin.getDuelConfig(), "sent", "{player}", target.getName());
        if (plugin.getPlayerSettingsService() == null
                || plugin.getPlayerSettingsService().getBooleanOrDefault(target, "duel-requests", true)) {
            chatService.sendChallenge(target, request);
        }
        return true;
    }

    public boolean accept(Player target) {
        Optional<DuelRequest> requestOpt = incoming(target.getUniqueId());
        if (requestOpt.isEmpty()) {
            duelFail(target, "no-request");
            return false;
        }
        DuelRequest request = requestOpt.get();
        Player challenger = Bukkit.getPlayer(request.challengerId());
        if (challenger == null || !challenger.isOnline()) {
            clearRequest(request);
            duelFail(target, "offline");
            return false;
        }
        if (isInDuel(target.getUniqueId()) || isInDuel(request.challengerId())) {
            clearRequest(request);
            duelFail(target, "in-duel");
            return false;
        }

        clearRequest(request);
        beginDuel(challenger, target);
        return true;
    }

    public boolean deny(Player target) {
        Optional<DuelRequest> requestOpt = incoming(target.getUniqueId());
        if (requestOpt.isEmpty()) {
            duelFail(target, "no-request");
            return false;
        }
        DuelRequest request = requestOpt.get();
        clearRequest(request);
        MessageUtil.sendFeature(target, plugin.getDuelConfig(), "denied-self", "{player}", request.challengerName());
        Player challenger = Bukkit.getPlayer(request.challengerId());
        if (challenger != null) {
            MessageUtil.sendFeature(challenger, plugin.getDuelConfig(), "denied", "{player}", target.getName());
        }
        return true;
    }

    public boolean cancel(Player challenger) {
        Optional<DuelRequest> requestOpt = outgoing(challenger.getUniqueId());
        if (requestOpt.isEmpty()) {
            duelFail(challenger, "no-outgoing");
            return false;
        }
        DuelRequest request = requestOpt.get();
        clearRequest(request);
        MessageUtil.sendFeature(challenger, plugin.getDuelConfig(), "cancelled");
        Player target = Bukkit.getPlayer(request.targetId());
        if (target != null) {
            MessageUtil.sendFeature(target, plugin.getDuelConfig(), "cancelled-target",
                    "{player}", challenger.getName());
        }
        return true;
    }

    public boolean requestDraw(Player player) {
        ActiveDuel duel = active.get(player.getUniqueId());
        if (duel == null) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "not-in-duel");
            return false;
        }
        UUID opponentId = duel.opponent(player.getUniqueId());
        Player opponent = opponentId != null ? Bukkit.getPlayer(opponentId) : null;
        if (opponent == null) {
            return false;
        }
        if (duel.isDrawRequested(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getDuelConfig(), "draw-already");
            return false;
        }
        duel.setDrawRequested(player.getUniqueId(), true);
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), "draw-sent");
        MessageUtil.sendFeature(opponent, plugin.getDuelConfig(), "draw-received",
                "{player}", player.getName());
        if (duel.bothRequestedDraw()) {
            finishDraw(duel);
        }
        return true;
    }

    public void handleDeath(Player loser) {
        ActiveDuel duel = active.remove(loser.getUniqueId());
        if (duel == null) {
            return;
        }
        UUID winnerId = duel.opponent(loser.getUniqueId());
        active.remove(winnerId);
        Player winner = winnerId != null ? Bukkit.getPlayer(winnerId) : null;
        finishDuel(winner, loser, false, "death", duel);
    }

    public void handleQuit(Player quitter) {
        ActiveDuel duel = active.remove(quitter.getUniqueId());
        if (duel != null) {
            UUID opponentId = duel.opponent(quitter.getUniqueId());
            active.remove(opponentId);
            Player opponent = opponentId != null ? Bukkit.getPlayer(opponentId) : null;
            finishDuel(opponent, quitter, true, "forfeit", duel);
            return;
        }
        synchronized (queue) {
            if (queue.remove(quitter.getUniqueId())) {
                stopQueueEffects(quitter);
            }
        }
        outgoing.remove(quitter.getUniqueId());
        DuelRequest incomingRequest = incoming.remove(quitter.getUniqueId());
        if (incomingRequest != null) {
            outgoing.remove(incomingRequest.challengerId());
        }
        countdownFrozen.remove(quitter.getUniqueId());
    }

    private void beginDuel(Player one, Player two) {
        stopQueueEffects(one);
        stopQueueEffects(two);
        DuelArenaService arenaService = plugin.getDuelArenaService();
        Optional<DuelArena> arenaOpt = arenaService != null ? arenaService.randomArena() : Optional.empty();
        String arenaName = arenaOpt.map(DuelArena::name).orElse("default");
        String replayId = plugin.getDuelReplayRecorder() != null
                ? plugin.getDuelReplayRecorder().start(one, two, arenaName)
                : DuelReplayRecorder.generateId();

        ActiveDuel duel = new ActiveDuel(one.getUniqueId(), two.getUniqueId(), 0, arenaName, replayId);
        active.put(one.getUniqueId(), duel);
        active.put(two.getUniqueId(), duel);

        countdownFrozen.add(one.getUniqueId());
        countdownFrozen.add(two.getUniqueId());

        if (arenaOpt.isPresent() && arenaService != null) {
            arenaService.teleportPair(one, two, arenaOpt.get());
        }

        int countdown = plugin.getDuelConfig().getInt("settings.countdown-seconds", 5);
        runTitleCountdown(one, two, countdown, () -> startFight(one, two, duel));
    }

    private void startFight(Player one, Player two, ActiveDuel duel) {
        countdownFrozen.remove(one.getUniqueId());
        countdownFrozen.remove(two.getUniqueId());
        if (!one.isOnline() || !two.isOnline()) {
            cleanupFight(one.getUniqueId(), two.getUniqueId());
            return;
        }

        duel.markFightStarted();
        SoundUtil.play(one, plugin.getDuelConfig(), "start");
        SoundUtil.play(two, plugin.getDuelConfig(), "start");

        startReplayTask(one, two);
        startOddsTask(one, two);
        startFightTimer(one, two, duel);
    }

    private void startReplayTask(Player one, Player two) {
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!one.isOnline() || !two.isOnline() || !isInDuel(one.getUniqueId())) {
                BukkitTask existing = replayTasks.remove(one.getUniqueId());
                if (existing != null) {
                    existing.cancel();
                }
                replayTasks.remove(two.getUniqueId());
                return;
            }
            if (plugin.getDuelReplayRecorder() != null) {
                plugin.getDuelReplayRecorder().tick(one, two);
            }
        }, 1L, 1L);
        replayTasks.put(one.getUniqueId(), task);
        replayTasks.put(two.getUniqueId(), task);
    }

    private void startOddsTask(Player one, Player two) {
        if (oddsTask != null && !oddsTask.isCancelled()) {
            return;
        }
        long interval = plugin.getDuelConfig().getLong("settings.odds-actionbar-interval-ticks", 40L);
        oddsTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : new ArrayList<>(active.keySet())) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    continue;
                }
                ActiveDuel duel = active.get(uuid);
                if (duel == null) {
                    continue;
                }
                UUID opponentId = duel.opponent(uuid);
                Player opponent = opponentId != null ? Bukkit.getPlayer(opponentId) : null;
                if (opponent == null) {
                    continue;
                }
                DuelStatsService stats = plugin.getDuelStatsService();
                int opponentPercent = stats != null ? stats.winPercent(opponentId) : 0;
                FileConfiguration config = plugin.getDuelConfig();
                String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
                String accent = config.getString("accent", "&#FF5555");
                String template = config.getString("messages.odds.message",
                        "{prefix} &#FFFFFF{player} &7has a {accent}{percent}% &7chance to win");
                player.sendActionBar(TextUtil.parse(template
                        .replace("{prefix}", prefix)
                        .replace("{accent}", accent)
                        .replace("{percent}", String.valueOf(opponentPercent))
                        .replace("{player}", opponent.getName())
                        .replace("{self}", String.valueOf(opponentPercent))
                        .replace("{opponent}", String.valueOf(opponentPercent))));
            }
            if (active.isEmpty() && oddsTask != null) {
                oddsTask.cancel();
                oddsTask = null;
            }
        }, interval, interval);
    }

    private void startFightTimer(Player one, Player two, ActiveDuel duel) {
        long limitMinutes = plugin.getDuelConfig().getLong("settings.fight-limit-minutes", 10L);
        long ticks = limitMinutes * 60L * 20L;
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!isInDuel(one.getUniqueId()) || !isInDuel(two.getUniqueId())) {
                return;
            }
            finishDraw(duel);
        }, ticks);
        fightTimers.put(one.getUniqueId(), task);
        fightTimers.put(two.getUniqueId(), task);
    }

    private void runTitleCountdown(Player one, Player two, int seconds, Runnable onComplete) {
        if (!one.isOnline() || !two.isOnline()) {
            countdownFrozen.remove(one.getUniqueId());
            countdownFrozen.remove(two.getUniqueId());
            return;
        }
        if (seconds <= 0) {
            clearCountdownTitle(one);
            clearCountdownTitle(two);
            showFightTitle(one);
            showFightTitle(two);
            onComplete.run();
            return;
        }
        showCountdownTitle(one, seconds);
        showCountdownTitle(two, seconds);
        SoundUtil.play(one, plugin.getDuelConfig(), "countdown-tick");
        SoundUtil.play(two, plugin.getDuelConfig(), "countdown-tick");
        Bukkit.getScheduler().runTaskLater(plugin,
                () -> runTitleCountdown(one, two, seconds - 1, onComplete), 20L);
    }

    private void showCountdownTitle(Player player, int seconds) {
        FileConfiguration config = plugin.getDuelConfig();
        String accent = config.getString("accent", "&#FF5555");
        String titleRaw = config.getString("messages.countdown-title.message",
                        "{accent}&l" + TextUtil.toTinyCaps("duel"))
                .replace("{accent}", accent);
        String subtitleRaw = config.getString("messages.countdown-subtitle.message",
                        "&#FFFFFFStarting in {accent}{seconds}")
                .replace("{accent}", accent)
                .replace("{seconds}", String.valueOf(seconds));
        Title.Times times = Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(900), Duration.ofMillis(200));
        player.showTitle(Title.title(TextUtil.parse(titleRaw), TextUtil.parse(subtitleRaw), times));
    }

    private void clearCountdownTitle(Player player) {
        player.clearTitle();
    }

    private void showFightTitle(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        FileConfiguration config = plugin.getDuelConfig();
        String accent = config.getString("accent", "&#FF0000");
        String titleRaw = config.getString("messages.fight-title.message", "{accent}&lFIGHT!")
                .replace("{accent}", accent);
        Title.Times times = Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1200), Duration.ofMillis(400));
        player.showTitle(Title.title(TextUtil.parse(titleRaw), net.kyori.adventure.text.Component.empty(), times));
    }

    private void duelFail(Player player, String messageKey, String... placeholders) {
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), messageKey, placeholders);
        SoundUtil.playError(player, plugin.getDuelConfig());
    }

    private void finishDraw(ActiveDuel duel) {
        Player one = Bukkit.getPlayer(duel.playerOne());
        Player two = Bukkit.getPlayer(duel.playerTwo());
        active.remove(duel.playerOne());
        active.remove(duel.playerTwo());
        cleanupFight(duel.playerOne(), duel.playerTwo());
        if (one != null) {
            showDrawTitle(one);
            sendToSpawn(one);
        }
        if (two != null) {
            showDrawTitle(two);
            sendToSpawn(two);
        }
        saveReplay(duel, "draw", null);
    }

    private void showDrawTitle(Player player) {
        if (player == null) {
            return;
        }
        FileConfiguration config = plugin.getDuelConfig();
        String titleRaw = config.getString("messages.draw-title.message", "&7Draw");
        String subtitleRaw = config.getString("messages.draw-subtitle.message", "&fNo one died");
        player.showTitle(Title.title(TextUtil.parse(titleRaw), TextUtil.parse(subtitleRaw),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(2), Duration.ofMillis(500))));
    }

    private void finishDuel(Player winner, Player loser, boolean forfeit, String event, ActiveDuel duel) {
        cleanupFight(winner != null ? winner.getUniqueId() : null,
                loser != null ? loser.getUniqueId() : null);

        if (winner != null && loser != null) {
            DuelStatsService stats = plugin.getDuelStatsService();
            if (stats != null) {
                stats.recordWin(winner.getUniqueId());
                stats.recordLoss(loser.getUniqueId());
            }
            if (plugin.getGoliathService() != null) {
                plugin.getGoliathService().onDuelFinished(winner, loser, 0, forfeit, duel.replayId());
            }
        }

        if (duel != null) {
            saveReplay(duel, event, winner != null ? winner.getName() : null);
        }

        boolean lootPhase = !forfeit && "death".equals(event) && winner != null && loser != null
                && plugin.getDuelSpectatorService() != null;

        if (winner != null) {
            showWinTitle(winner, loser != null ? loser.getName() : "opponent", lootPhase, forfeit);
            SoundUtil.playFollowing(winner, plugin.getDuelConfig(), "win-music");
            if (lootPhase) {
                plugin.getDuelSpectatorService().handleDuelDeath(winner, loser);
            } else {
                sendToSpawn(winner);
            }
        }
        if (loser != null) {
            showLossTitle(loser, winner != null ? winner.getName() : "opponent");
            if (!"death".equals(event) || forfeit) {
                sendToSpawn(loser);
            }
        }
    }

    private void showWinTitle(Player winner, String loserName, boolean lootPhase, boolean forfeit) {
        FileConfiguration config = plugin.getDuelConfig();
        String titleRaw = config.getString("messages.won-title.message", "&#FFD700&lVICTORY");
        String subtitleKey = lootPhase ? "messages.won-subtitle-loot.message" : "messages.won-subtitle.message";
        String subtitleDefault = lootPhase
                ? "&fPick up the loot!"
                : (forfeit ? "&f{player} forfeited" : "&fYou beat &#FFD700{player}");
        String subtitleRaw = config.getString(subtitleKey, subtitleDefault)
                .replace("{player}", loserName);
        winner.showTitle(Title.title(TextUtil.parse(titleRaw), TextUtil.parse(subtitleRaw),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(3), Duration.ofMillis(600))));
    }

    private void showLossTitle(Player loser, String winnerName) {
        FileConfiguration config = plugin.getDuelConfig();
        String titleRaw = config.getString("messages.lost-title.message", "&#FF5555&lDEFEAT");
        String subtitleRaw = config.getString("messages.lost-subtitle.message", "&7{player} won the duel")
                .replace("{player}", winnerName);
        loser.showTitle(Title.title(TextUtil.parse(titleRaw), TextUtil.parse(subtitleRaw),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(3), Duration.ofMillis(600))));
    }

    private void saveReplay(ActiveDuel duel, String event, String winnerName) {
        if (plugin.getDuelReplayRecorder() == null) {
            return;
        }
        // replays are admin-facing: announce via Discord webhook only, never chat
        plugin.getDuelReplayRecorder().finish(duel.playerOne(), event).ifPresent(stored ->
                sendReplayWebhook(duel, event, winnerName, stored.id()));
    }

    private void sendReplayWebhook(ActiveDuel duel, String event, String winnerName, String replayId) {
        String webhookUrl = plugin.getDuelConfig().getString("settings.replay-webhook-url", "").trim();
        if (webhookUrl.isEmpty()) {
            return;
        }
        String one = Bukkit.getOfflinePlayer(duel.playerOne()).getName();
        String two = Bukkit.getOfflinePlayer(duel.playerTwo()).getName();
        String outcome = winnerName != null ? winnerName + " won (" + event + ")" : event;
        String json = "{\"embeds\":[{"
                + "\"title\":\"Duel Replay\","
                + "\"color\":15548997,"
                + "\"fields\":["
                + "{\"name\":\"Players\",\"value\":\"" + jsonEscape(one + " vs " + two) + "\",\"inline\":true},"
                + "{\"name\":\"Outcome\",\"value\":\"" + jsonEscape(outcome) + "\",\"inline\":true},"
                + "{\"name\":\"Arena\",\"value\":\"" + jsonEscape(duel.arenaName()) + "\",\"inline\":true},"
                + "{\"name\":\"Replay ID\",\"value\":\"`" + jsonEscape(replayId) + "`\",\"inline\":false}"
                + "]}]}";
        java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(webhookUrl))
                .header("Content-Type", "application/json")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(json))
                .build();
        REPLAY_HTTP.sendAsync(request, java.net.http.HttpResponse.BodyHandlers.discarding())
                .whenComplete((response, error) -> {
                    if (error != null) {
                        plugin.getLogger().warning("Duel replay webhook failed: " + error.getMessage());
                    } else if (response.statusCode() >= 300) {
                        plugin.getLogger().warning("Duel replay webhook failed: HTTP " + response.statusCode());
                    }
                });
    }

    private static final java.net.http.HttpClient REPLAY_HTTP = java.net.http.HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private static String jsonEscape(String value) {
        if (value == null) {
            return "unknown";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }

    private void cleanupFight(UUID one, UUID two) {
        if (one != null) {
            countdownFrozen.remove(one);
            cancelTask(fightTimers.remove(one));
            cancelTask(replayTasks.remove(one));
        }
        if (two != null) {
            countdownFrozen.remove(two);
            cancelTask(fightTimers.remove(two));
            cancelTask(replayTasks.remove(two));
        }
    }

    private static void cancelTask(BukkitTask task) {
        if (task != null) {
            task.cancel();
        }
    }

    private void sendToSpawn(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (plugin.getSpawnTeleportService() != null) {
            plugin.getSpawnTeleportService().teleportToDefault(player);
        }
    }

    private void clearRequest(DuelRequest request) {
        incoming.remove(request.targetId());
        outgoing.remove(request.challengerId());
    }

    private boolean isExpired(DuelRequest request) {
        long expireSeconds = plugin.getDuelConfig().getLong("settings.request-expire-seconds", 60);
        if (request.isExpired(expireSeconds * 1000L)) {
            clearRequest(request);
            return true;
        }
        return false;
    }

    private void startQueueEffects(Player player) {
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        queueJoinedAt.put(uuid, now);
        queueMusicLastPlayed.put(uuid, now);
        playQueueMusic(player);
        ensureQueueTask();
        updateQueueActionbar(player);
    }

    private void stopQueueEffects(Player player) {
        UUID uuid = player.getUniqueId();
        queueJoinedAt.remove(uuid);
        queueMusicLastPlayed.remove(uuid);
        SoundUtil.stop(player, plugin.getDuelConfig(), "queue-music");
        player.sendActionBar(TextUtil.parse(""));
        if (queueJoinedAt.isEmpty() && queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }
    }

    private void ensureQueueTask() {
        if (queueTask != null && !queueTask.isCancelled()) {
            return;
        }
        long interval = plugin.getDuelConfig().getLong("settings.queue-actionbar-interval-ticks", 20L);
        queueTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickQueue, interval, interval);
    }

    private void tickQueue() {
        if (queueJoinedAt.isEmpty()) {
            if (queueTask != null) {
                queueTask.cancel();
                queueTask = null;
            }
            return;
        }

        long now = System.currentTimeMillis();
        long musicLoopMs = plugin.getDuelConfig().getLong("settings.queue-music-loop-seconds", 185L) * 1000L;

        Iterator<Map.Entry<UUID, Long>> iterator = queueJoinedAt.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            UUID playerId = entry.getKey();
            if (!isQueued(playerId)) {
                iterator.remove();
                queueMusicLastPlayed.remove(playerId);
                continue;
            }
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                iterator.remove();
                queueMusicLastPlayed.remove(playerId);
                continue;
            }
            updateQueueActionbar(player);
            long lastMusic = queueMusicLastPlayed.getOrDefault(playerId, entry.getValue());
            if (now - lastMusic >= musicLoopMs) {
                playQueueMusic(player);
                queueMusicLastPlayed.put(playerId, now);
            }
        }

        if (queueJoinedAt.isEmpty() && queueTask != null) {
            queueTask.cancel();
            queueTask = null;
        }
    }

    private void updateQueueActionbar(Player player) {
        Long joinedAt = queueJoinedAt.get(player.getUniqueId());
        if (joinedAt == null) {
            return;
        }
        long elapsedSeconds = Math.max(0L, (System.currentTimeMillis() - joinedAt) / 1000L);
        FileConfiguration config = plugin.getDuelConfig();
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
        String template = config.getString(
                "messages.queue-waiting.message",
                "{prefix} &#FF0000{time} &fin queue &7(/queue leave)");
        String message = template
                .replace("{prefix}", prefix)
                .replace("{time}", formatQueueWaitTime(elapsedSeconds))
                .replace("{position}", String.valueOf(Math.max(1, queuePosition(player.getUniqueId()))))
                .replace("{waiting}", String.valueOf(queueSize()));
        player.sendActionBar(TextUtil.parse(message));
    }

    private void playQueueMusic(Player player) {
        SoundUtil.playFollowing(player, plugin.getDuelConfig(), "queue-music");
    }

    static String formatQueueWaitTime(long elapsedSeconds) {
        if (elapsedSeconds < 60L) {
            return "< 1 min";
        }
        long minutes = (elapsedSeconds + 59L) / 60L;
        return "> " + minutes + " min";
    }
}
