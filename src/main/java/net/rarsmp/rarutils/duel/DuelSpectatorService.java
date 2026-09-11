package net.rarsmp.rarutils.duel;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DuelSpectatorService {

    private final RarUtils plugin;
    private final Map<UUID, SpectatorSession> spectators = new ConcurrentHashMap<>();
    private final Map<UUID, LootSession> lootPhases = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> pendingSpectateTarget = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> lootTimers = new ConcurrentHashMap<>();
    private final ThreadLocal<Boolean> releasing = ThreadLocal.withInitial(() -> false);

    public DuelSpectatorService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void shutdown() {
        lootTimers.values().forEach(BukkitTask::cancel);
        lootTimers.clear();
        spectators.clear();
        lootPhases.clear();
        pendingSpectateTarget.clear();
    }

    public boolean isDuelSpectator(UUID playerId) {
        return spectators.containsKey(playerId);
    }

    public boolean isInLootPhase(UUID playerId) {
        return lootPhases.containsKey(playerId);
    }

    public void handleDuelDeath(Player winner, Player loser) {
        if (winner == null || loser == null) {
            return;
        }
        long lootMinutes = plugin.getDuelConfig().getLong("settings.loot-phase-minutes", 5L);
        long lootTicks = lootMinutes * 60L * 20L;

        pendingSpectateTarget.put(loser.getUniqueId(), winner.getUniqueId());
        spectators.put(loser.getUniqueId(), new SpectatorSession(winner.getUniqueId(), System.currentTimeMillis()));
        lootPhases.put(winner.getUniqueId(), new LootSession(loser.getUniqueId(), System.currentTimeMillis()));

        BukkitTask existing = lootTimers.remove(winner.getUniqueId());
        if (existing != null) {
            existing.cancel();
        }
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin,
                () -> endLootPhase(winner.getUniqueId()), lootTicks);
        lootTimers.put(winner.getUniqueId(), task);

        if (loser.isOnline() && loser.getGameMode() != GameMode.SPECTATOR) {
            applySpectator(loser, winner);
        }
        startLootActionbar(winner, lootMinutes * 60L);
    }

    public void onRespawn(Player player) {
        UUID targetId = pendingSpectateTarget.remove(player.getUniqueId());
        if (targetId == null) {
            return;
        }
        Player target = Bukkit.getPlayer(targetId);
        if (target != null && target.isOnline()) {
            applySpectator(player, target);
        }
    }

    public boolean releaseToSpawn(Player player) {
        if (!isDuelSpectator(player.getUniqueId())) {
            return false;
        }
        spectators.remove(player.getUniqueId());
        pendingSpectateTarget.remove(player.getUniqueId());
        releasing.set(true);
        try {
            player.setSpectatorTarget(null);
            player.setGameMode(GameMode.SURVIVAL);
        } finally {
            releasing.set(false);
        }
        if (plugin.getSpawnTeleportService() != null) {
            plugin.getSpawnTeleportService().teleportToDefault(player);
        }
        MessageUtil.sendFeature(player, plugin.getDuelConfig(), "spectate-left");
        return true;
    }

    public boolean finishLootPhaseEarly(Player player) {
        if (!isInLootPhase(player.getUniqueId())) {
            return false;
        }
        endLootPhase(player.getUniqueId());
        return true;
    }

    public void reapplySpectatorIfNeeded(Player player) {
        if (releasing.get() || player == null || !player.isOnline() || !isDuelSpectator(player.getUniqueId())) {
            return;
        }
        SpectatorSession session = spectators.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        Player target = Bukkit.getPlayer(session.targetId());
        if (target == null || !target.isOnline()) {
            return;
        }
        if (player.getGameMode() != GameMode.SPECTATOR
                || player.getSpectatorTarget() == null
                || !player.getSpectatorTarget().getUniqueId().equals(session.targetId())) {
            applySpectator(player, target);
        }
    }

    public void spectateTarget(Player viewer, Player target) {
        if (viewer == null || target == null || !target.isOnline()) {
            return;
        }
        releasing.set(true);
        try {
            viewer.setGameMode(GameMode.SPECTATOR);
            viewer.setSpectatorTarget(target);
        } finally {
            releasing.set(false);
        }
        spectators.put(viewer.getUniqueId(), new SpectatorSession(target.getUniqueId(), System.currentTimeMillis()));
        MessageUtil.sendFeature(viewer, plugin.getDuelConfig(), "spectate-watching",
                "{player}", target.getName());
    }

    public List<SpectateMatch> listMatches(String search, DuelSpectateSort sort) {
        List<SpectateMatch> matches = new ArrayList<>();
        String needle = search == null ? "" : search.trim().toLowerCase();

        for (Map.Entry<UUID, LootSession> entry : lootPhases.entrySet()) {
            UUID winnerId = entry.getKey();
            LootSession session = entry.getValue();
            Player winner = Bukkit.getPlayer(winnerId);
            Player loser = Bukkit.getPlayer(session.loserId());
            if (winner == null || !winner.isOnline()) {
                continue;
            }
            String winnerName = winner.getName();
            String loserName = loser != null ? loser.getName() : Bukkit.getOfflinePlayer(session.loserId()).getName();
            if (loserName == null) {
                loserName = "Unknown";
            }
            if (!needle.isBlank()
                    && !winnerName.toLowerCase().contains(needle)
                    && !loserName.toLowerCase().contains(needle)) {
                continue;
            }
            matches.add(new SpectateMatch(winnerId, winnerName, session.loserId(), loserName, session.startedAt()));
        }

        matches.sort(sort.comparator());
        return matches;
    }

    public boolean shouldBlockGamemodeChange(Player player, GameMode newMode) {
        if (releasing.get()) {
            return false;
        }
        return isDuelSpectator(player.getUniqueId()) && newMode != GameMode.SPECTATOR;
    }

    public void cleanupPlayer(UUID playerId) {
        spectators.remove(playerId);
        pendingSpectateTarget.remove(playerId);
        LootSession loot = lootPhases.remove(playerId);
        if (loot != null) {
            spectators.remove(loot.loserId());
            pendingSpectateTarget.remove(loot.loserId());
        }
        BukkitTask task = lootTimers.remove(playerId);
        if (task != null) {
            task.cancel();
        }
    }

    private void endLootPhase(UUID winnerId) {
        lootTimers.remove(winnerId);
        LootSession session = lootPhases.remove(winnerId);
        if (session == null) {
            return;
        }
        Player winner = Bukkit.getPlayer(winnerId);
        if (winner != null && winner.isOnline()) {
            net.rarsmp.rarutils.util.SoundUtil.stop(winner, plugin.getDuelConfig(), "win-music");
            winner.sendActionBar(TextUtil.parse(""));
            if (plugin.getSpawnTeleportService() != null) {
                plugin.getSpawnTeleportService().teleportToDefault(winner);
            }
        }
        Player loser = Bukkit.getPlayer(session.loserId());
        if (loser != null && loser.isOnline() && isDuelSpectator(loser.getUniqueId())) {
            releaseToSpawn(loser);
        }
    }

    private void applySpectator(Player loser, Player winner) {
        releasing.set(true);
        try {
            loser.setGameMode(GameMode.SPECTATOR);
            loser.setSpectatorTarget(winner);
        } finally {
            releasing.set(false);
        }
    }

    private void startLootActionbar(Player winner, long totalSeconds) {
        long interval = plugin.getDuelConfig().getLong("settings.loot-actionbar-interval-ticks", 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!isInLootPhase(winner.getUniqueId()) || !winner.isOnline()) {
                task.cancel();
                return;
            }
            LootSession session = lootPhases.get(winner.getUniqueId());
            if (session == null) {
                task.cancel();
                return;
            }
            long elapsed = Math.max(0L, (System.currentTimeMillis() - session.startedAt()) / 1000L);
            long remaining = Math.max(0L, totalSeconds - elapsed);
            String prefix = TextUtil.normalizePrefix(plugin.getDuelConfig().getString("prefix", ""));
            String template = plugin.getDuelConfig().getString("messages.loot-phase-timer.message",
                    "{prefix} &#FFD700{time} &fto pick up the loot &7(/spawn when done)");
            String clock = String.format("%d:%02d", remaining / 60L, remaining % 60L);
            winner.sendActionBar(TextUtil.parse(template
                    .replace("{prefix}", prefix)
                    .replace("{time}", clock)));
        }, interval, interval);
    }

    public record SpectatorSession(UUID targetId, long startedAt) {
    }

    public record LootSession(UUID loserId, long startedAt) {
    }

    public record SpectateMatch(UUID winnerId, String winnerName, UUID loserId, String loserName, long startedAt) {
    }
}
