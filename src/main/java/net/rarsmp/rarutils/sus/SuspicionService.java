package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.Punishment;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class SuspicionService {

    public static final class SuspicionEntry {
        private final UUID playerId;
        private volatile String playerName;
        private final CopyOnWriteArrayList<String> reasons = new CopyOnWriteArrayList<>();
        private final long firstFlaggedAt;
        private volatile long lastFlaggedAt;
        private volatile String lastReason;

        SuspicionEntry(UUID playerId, String playerName, String reason, long atMs) {
            this.playerId = playerId;
            this.playerName = playerName;
            this.firstFlaggedAt = atMs;
            this.lastFlaggedAt = atMs;
            this.lastReason = reason;
            this.reasons.add(reason);
        }

        public UUID playerId() {
            return playerId;
        }

        public String playerName() {
            return playerName;
        }

        public List<String> reasons() {
            return List.copyOf(reasons);
        }

        public long firstFlaggedAt() {
            return firstFlaggedAt;
        }

        public long lastFlaggedAt() {
            return lastFlaggedAt;
        }

        public String lastReason() {
            return lastReason == null ? "" : lastReason;
        }

        public long secondsFlagged() {
            return Math.max(0L, (System.currentTimeMillis() - firstFlaggedAt) / 1000L);
        }

        void addReason(String reason, long atMs) {
            if (!reasons.contains(reason)) {
                reasons.add(reason);
            }
            lastReason = reason;
            lastFlaggedAt = atMs;
        }

        void upsertPrefixedReason(String reasonPrefix, String reason, long atMs) {
            String prefix = reasonPrefix.toLowerCase(java.util.Locale.ROOT);
            reasons.removeIf(existing -> existing.toLowerCase(java.util.Locale.ROOT).startsWith(prefix));
            reasons.add(reason);
            lastReason = reason;
            lastFlaggedAt = atMs;
        }

        void syncExternalReasons(String source, java.util.Collection<String> externalReasons, long atMs) {
            reasons.removeIf(reason -> AnticheatBridge.matchesSource(reason, source));
            String newest = null;
            for (String reason : externalReasons) {
                if (reason != null && !reason.isBlank()) {
                    if (!reasons.contains(reason)) {
                        reasons.add(reason);
                    }
                    newest = reason;
                }
            }
            if (newest != null) {
                lastReason = newest;
                lastFlaggedAt = atMs;
            }
        }

        void updateName(String name) {
            if (name != null && !name.isBlank()) {
                playerName = name;
            }
        }
    }

    private final RarUtils plugin;
    private final Map<UUID, SuspicionEntry> entries = new ConcurrentHashMap<>();

    public SuspicionService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void flag(Player player, String reason) {
        if (player == null || reason == null || reason.isBlank()) {
            return;
        }
        flag(player.getUniqueId(), player.getName(), reason);
    }

    public void flag(UUID playerId, String playerName, String reason) {
        if (playerId == null || reason == null || reason.isBlank()) {
            return;
        }
        if (isBanned(playerId)) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean[] newlyAdded = {false};
        entries.compute(playerId, (id, existing) -> {
            if (existing == null) {
                newlyAdded[0] = true;
                return new SuspicionEntry(id, safeName(playerName, id), reason, now);
            }
            int before = existing.reasons.size();
            existing.updateName(safeName(playerName, id));
            existing.addReason(reason, now);
            newlyAdded[0] = existing.reasons.size() > before;
            return existing;
        });
        if (newlyAdded[0]) {
            notifyStaff(playerId, safeName(playerName, playerId), reason);
        }
    }

    /** Adds anticheat poll results without staff alerts. */
    public void flagSilent(Player player, String reason) {
        if (player == null || reason == null || reason.isBlank()) {
            return;
        }
        flagSilent(player.getUniqueId(), player.getName(), reason);
    }

    /** Adds or refreshes a single anticheat check line (same check prefix replaces the old one). */
    public void flagAnticheat(Player player, String source, String check, int vl) {
        if (player == null || source == null || source.isBlank() || check == null || check.isBlank()) {
            return;
        }
        if (isBanned(player.getUniqueId())) {
            return;
        }
        String reason = vl >= 0
                ? source + ": " + check + " (" + vl + " VL)"
                : source + ": " + check;
        long now = System.currentTimeMillis();
        String prefix = (source + ": " + check).toLowerCase(java.util.Locale.ROOT);
        entries.compute(player.getUniqueId(), (id, existing) -> {
            if (existing == null) {
                return new SuspicionEntry(id, player.getName(), reason, now);
            }
            existing.updateName(player.getName());
            existing.upsertPrefixedReason(prefix, reason, now);
            return existing;
        });
    }

    public void syncExternalFlags(Player player, String source, List<String> reasons) {
        if (player == null || source == null || source.isBlank() || isBanned(player.getUniqueId())) {
            return;
        }
        if (reasons == null || reasons.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        entries.compute(player.getUniqueId(), (id, existing) -> {
            if (existing == null) {
                existing = new SuspicionEntry(id, player.getName(), reasons.get(0), now);
            } else {
                existing.updateName(player.getName());
            }
            existing.syncExternalReasons(source, reasons, now);
            return existing;
        });
    }

    public void flagSilent(UUID playerId, String playerName, String reason) {
        if (playerId == null || reason == null || reason.isBlank() || isBanned(playerId)) {
            return;
        }
        long now = System.currentTimeMillis();
        entries.compute(playerId, (id, existing) -> {
            if (existing == null) {
                return new SuspicionEntry(id, safeName(playerName, id), reason, now);
            }
            existing.updateName(safeName(playerName, id));
            existing.addReason(reason, now);
            return existing;
        });
    }

    public void clear(UUID playerId) {
        entries.remove(playerId);
    }

    public List<SuspicionEntry> sortedEntries() {
        mergeAnticheatFlags();
        pruneBanned();
        List<SuspicionEntry> list = new ArrayList<>(entries.values());
        list.sort(Comparator
                .comparingInt((SuspicionEntry e) -> SusScoring.totalScore(plugin.getSusConfig(), e)).reversed()
                .thenComparingLong(SuspicionEntry::lastFlaggedAt).reversed());
        return list;
    }

    public int scoreForReason(String reason) {
        return SusScoring.scoreForReason(plugin.getSusConfig(), reason);
    }

    public int totalScore(SuspicionEntry entry) {
        return SusScoring.totalScore(plugin.getSusConfig(), entry);
    }

    public SusScoring.RiskLevel riskLevel(int score) {
        return SusScoring.riskLevel(plugin.getSusConfig(), score);
    }

    public String formatRiskBesideName(SuspicionEntry entry) {
        return SusScoring.formatBesideName(plugin.getSusConfig(), totalScore(entry));
    }

    public int maxScore() {
        return SusScoring.maxScore(plugin.getSusConfig());
    }

    public SuspicionEntry entry(UUID playerId) {
        mergeAnticheatFlags();
        return entries.get(playerId);
    }

    public boolean isBanned(UUID playerId) {
        if (plugin.getPunishmentManager() == null) {
            return false;
        }
        Punishment ban = plugin.getPunishmentManager().getActiveBan(playerId);
        return ban != null && ban.isActive() && !ban.isExpired();
    }

    public boolean canTeleportTo(UUID playerId) {
        if (isBanned(playerId)) {
            return false;
        }
        Player online = Bukkit.getPlayer(playerId);
        return online != null && online.isOnline();
    }

    private void pruneBanned() {
        entries.keySet().removeIf(this::isBanned);
    }

    private void notifyStaff(UUID playerId, String playerName, String reason) {
        if (!plugin.getSusConfig().getBoolean("alerts.enabled", true)) {
            return;
        }
        String permission = plugin.getSusConfig().getString("alerts.permission", "rarutils.sus");
        String prefix = plugin.getSusConfig().getString("prefix", "&#FF5555&lSUS &#888888▶");
        String message = prefix + " &#FFFFFF" + playerName + " &#AAAAAA— &#FF5555" + reason;
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (!staff.hasPermission(permission)) {
                continue;
            }
            if (staff.getUniqueId().equals(playerId)) {
                continue;
            }
            if (plugin.getStaffSettingsService() != null
                    && !plugin.getStaffSettingsService().wantsAlert(staff, "sus-alerts")) {
                continue;
            }
            staff.sendMessage(net.rarsmp.rarutils.util.TextUtil.parse(message));
        }
    }

    private void mergeAnticheatFlags() {
        mergeVulcanFlags();
        mergeGrimFlags();
        mergeMatrixFlags();
        mergeExploitFixerFlags();
    }

    private void mergeVulcanFlags() {
        if (!plugin.getSusConfig().getBoolean("anticheat.vulcan", true)) {
            return;
        }
        if (AnticheatBridge.vulcanPlugin() == null) {
            return;
        }
        int minVl = Math.max(0, plugin.getSusConfig().getInt("anticheat.vulcan-min-vl", 1));
        for (Player online : Bukkit.getOnlinePlayers()) {
            List<String> flags = AnticheatBridge.pollVulcanFlags(online, minVl);
            if (!flags.isEmpty()) {
                syncExternalFlags(online, "Vulcan", flags);
            }
        }
    }

    private void mergeGrimFlags() {
        if (!plugin.getSusConfig().getBoolean("anticheat.grim", true)) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("GrimAC")) {
            return;
        }
        try {
            Class<?> apiClass = Class.forName("ac.grim.grimac.api.GrimAbstractAPI");
            Object api = Bukkit.getServicesManager().load(apiClass);
            if (api == null) {
                return;
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                Object violations = apiClass.getMethod("getViolations", Player.class).invoke(api, online);
                if (violations == null) {
                    continue;
                }
                int total = (int) violations.getClass().getMethod("size").invoke(violations);
                if (total <= 0) {
                    continue;
                }
                flagSilent(online, "Grim (" + total + " flags)");
            }
        } catch (ReflectiveOperationException ignored) {
            // Grim API optional.
        }
    }

    private void mergeMatrixFlags() {
        if (!plugin.getSusConfig().getBoolean("anticheat.matrix", true)) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("Matrix")) {
            return;
        }
        try {
            Class<?> apiClass = Class.forName("me.rerere.matrix.api.MatrixAPI");
            Object api = apiClass.getMethod("getInstance").invoke(null);
            if (api == null) {
                return;
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                Object violationData = apiClass.getMethod("getViolations", Player.class).invoke(api, online);
                if (violationData == null) {
                    continue;
                }
                int total = (int) violationData.getClass().getMethod("getTotalViolations").invoke(violationData);
                if (total <= 0) {
                    continue;
                }
                flagSilent(online, "Matrix (" + total + " VL)");
            }
        } catch (ReflectiveOperationException ignored) {
            // Matrix API optional.
        }
    }

    private void mergeExploitFixerFlags() {
        if (!plugin.getSusConfig().getBoolean("anticheat.exploitfixer", true)) {
            return;
        }
        if (AnticheatBridge.exploitFixerPlugin() == null) {
            return;
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            List<String> flags = AnticheatBridge.pollExploitFixerFlags(online);
            if (!flags.isEmpty()) {
                syncExternalFlags(online, "ExploitFixer", flags);
            }
        }
    }

    private static String safeName(String name, UUID id) {
        if (name != null && !name.isBlank()) {
            return name;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
        return offline.getName() != null ? offline.getName() : id.toString().substring(0, 8);
    }

    public String formatDuration(long seconds) {
        if (seconds < 60) {
            return seconds + "s";
        }
        long minutes = seconds / 60;
        long rem = seconds % 60;
        return minutes + "m " + rem + "s";
    }
}
