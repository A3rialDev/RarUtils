package net.rarsmp.rarutils.vulcan;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.sus.AnticheatBridge;
import net.rarsmp.rarutils.util.ConfigLoader;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VulcanIntegrationService {

    private final RarUtils plugin;
    private final Map<UUID, Long> punishCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, Long> customFlagCooldown = new ConcurrentHashMap<>();
    private final Map<UUID, EnforcementState> enforcement = new ConcurrentHashMap<>();
    /** Cumulative flag count per player — survives kicks/rejoins so bans stay reachable. */
    private final Map<UUID, CumulativeVl> cumulativeVl = new ConcurrentHashMap<>();
    private FileConfiguration config;
    private int hooksRegistered;

    public VulcanIntegrationService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/vulcan-integration.yml");
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean enabled() {
        return plugin.getFeatureManager().isEnabled("vulcan-integration")
                && config.getBoolean("enabled", true);
    }

    public void registerHooks() {
        if (!enabled()) {
            return;
        }
        Plugin vulcan = AnticheatBridge.vulcanPlugin();
        if (vulcan == null) {
            return;
        }
        ClassLoader loader = AnticheatBridge.loader(vulcan);
        for (String eventClassName : AnticheatBridge.vulcanEventClassNames()) {
            if (hook(loader, eventClassName, EventPriority.HIGHEST, this::onVulcanEvent)) {
                hooksRegistered++;
            }
        }
        if (hooksRegistered > 0) {
            plugin.getLogger().info("Vulcan integration: " + hooksRegistered + " event hook(s) registered.");
        }
    }

    private boolean hook(ClassLoader loader, String eventClassName, EventPriority priority, EventConsumer consumer) {
        try {
            @SuppressWarnings("unchecked")
            Class<? extends Event> eventClass = (Class<? extends Event>) Class.forName(eventClassName, false, loader);
            EventExecutor executor = (listener, event) -> consumer.accept(event);
            Bukkit.getPluginManager().registerEvent(
                    eventClass, new org.bukkit.event.Listener() {}, priority, executor, plugin, false);
            return true;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private void onVulcanEvent(Event event) {
        if (!enabled()) {
            return;
        }
        if (AnticheatBridge.isVulcanPunishmentEvent(event)
                && config.getBoolean("cancel-vulcan-punishments", true)) {
            AnticheatBridge.cancelEvent(event);
            return;
        }
        Player player = AnticheatBridge.resolvePlayer(event);
        if (player == null || plugin.bypassesAnticheat(player)) {
            return;
        }
        String check = AnticheatBridge.resolveVulcanCheckName(event);
        int vl = AnticheatBridge.resolveVulcanVl(event);
        if (check == null || check.isBlank()) {
            return;
        }
        applyEnforcement(player, check);
        tryAutoPunish(player, check, vl);
    }

    public void applyEnforcement(Player player, String check) {
        if (!config.getBoolean("enforce.enabled", true)) {
            return;
        }
        String lower = check.toLowerCase(Locale.ROOT);
        long until = System.currentTimeMillis()
                + Math.max(500L, config.getLong("enforce.duration-ms", 4000L));
        EnforcementState state = enforcement.computeIfAbsent(player.getUniqueId(), id -> new EnforcementState());
        if (matchesAny(lower, config.getStringList("enforce.movement-keywords"))) {
            state.movementUntil = until;
            if (player.getLocation() != null) {
                state.safeLocation = player.getLocation().clone();
            }
        }
        if (matchesAny(lower, config.getStringList("enforce.combat-keywords"))) {
            state.combatUntil = until;
        }
    }

    public EnforcementState enforcementState(UUID playerId) {
        return enforcement.get(playerId);
    }

    public void clearPlayer(UUID playerId) {
        enforcement.remove(playerId);
        punishCooldown.remove(playerId);
        customFlagCooldown.remove(playerId);
    }

    /**
     * Allows local detectors (e.g. silent-aim heuristics) to feed the same enforcement/punish pipeline
     * as Vulcan events, without requiring Vulcan API support for that exact check.
     */
    public void handleCustomFlag(Player player, String check, int vl, long cooldownMs) {
        if (player == null || check == null || check.isBlank() || !enabled() || plugin.bypassesAnticheat(player)) {
            return;
        }
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        long minCooldown = Math.max(1000L, cooldownMs);
        Long last = customFlagCooldown.get(id);
        if (last != null && now - last < minCooldown) {
            return;
        }
        customFlagCooldown.put(id, now);
        applyEnforcement(player, check);
        tryAutoPunish(player, check, vl);
        if (config.getBoolean("flag-sus", true) && plugin.getSuspicionService() != null) {
            plugin.getSuspicionService().flagSilent(player, "Vulcan custom: " + check + " (" + vl + " VL)");
        }
    }

    private void tryAutoPunish(Player player, String check, int vl) {
        if (!config.getBoolean("auto-punish.enabled", true) || vl < 0) {
            return;
        }
        if (plugin.getPunishmentManager() == null) {
            return;
        }
        int effectiveVl = Math.max(vl, bumpCumulativeVl(player.getUniqueId()));
        String lowerCheck = check.toLowerCase(Locale.ROOT);
        PunishRule best = null;
        for (Map<?, ?> raw : config.getMapList("auto-punish.rules")) {
            Object minVlRaw = raw.get("min-vl");
            if (!(minVlRaw instanceof Number minVlNum)) {
                continue;
            }
            int minVl = minVlNum.intValue();
            if (effectiveVl < minVl) {
                continue;
            }
            Object checksRaw = raw.get("checks");
            List<String> checks = new java.util.ArrayList<>();
            if (checksRaw instanceof List<?> list) {
                for (Object entry : list) {
                    if (entry != null) {
                        checks.add(entry.toString());
                    }
                }
            }
            if (!matchesRuleCheck(lowerCheck, checks)) {
                continue;
            }
            PunishRule candidate = PunishRule.from(raw, minVl);
            if (best == null || candidate.minVl > best.minVl) {
                best = candidate;
            }
        }
        if (best == null) {
            return;
        }
        UUID id = player.getUniqueId();
        long cooldown = Math.max(30_000L, config.getLong("auto-punish.cooldown-ms", 120_000L));
        Long last = punishCooldown.get(id);
        long now = System.currentTimeMillis();
        if (last != null && now - last < cooldown) {
            return;
        }
        punishCooldown.put(id, now);
        String staff = config.getString("auto-punish.staff-name", "Anticheat");
        UUID staffUuid = UUID.fromString("00000000-0000-0000-0000-000000000001");
        long expiresAt = best.type == PunishType.BAN || best.type == PunishType.MUTE
                ? Punishment.parseDuration(best.duration)
                : -1L;
        Punishment punishment = plugin.getPunishmentManager().issue(
                id, player.getName(), best.type, best.reason, staffUuid, staff, expiresAt);
        if (best.type == PunishType.KICK && player.isOnline() && plugin.getPunishMessageService() != null) {
            player.kick(plugin.getPunishMessageService().getScreenComponent(
                    "kick-screen", "reason", best.reason, "staff", staff));
        }
        if (best.type == PunishType.BAN && player.isOnline()) {
            player.kick(net.rarsmp.rarutils.punish.BanScreen.build(punishment, plugin));
        }
        if (config.getBoolean("flag-sus", true) && plugin.getSuspicionService() != null) {
            plugin.getSuspicionService().flagSilent(player,
                    "Anticheat auto-" + best.type.name().toLowerCase(Locale.ROOT) + ": " + check + " (" + vl + " VL)");
        }
    }

    private static boolean matchesRuleCheck(String check, List<String> patterns) {
        if (patterns == null || patterns.isEmpty()) {
            return false;
        }
        for (String pattern : patterns) {
            if (pattern == null || pattern.isBlank()) {
                continue;
            }
            if ("*".equals(pattern.trim())) {
                return true;
            }
            if (check.contains(pattern.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesAny(String check, List<String> keywords) {
        if (keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword != null && !keyword.isBlank()
                    && check.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    private interface EventConsumer {
        void accept(Event event);
    }

    public static final class EnforcementState {
        volatile long movementUntil;
        volatile long combatUntil;
        volatile org.bukkit.Location safeLocation;
    }

    private record PunishRule(PunishType type, String reason, String duration, int minVl) {
        static PunishRule from(Map<?, ?> raw, int minVl) {
            Object typeRaw = raw.get("punish-type");
            PunishType type = PunishType.fromString(typeRaw != null ? typeRaw.toString() : "KICK");
            if (type == null) {
                type = PunishType.KICK;
            }
            Object reason = raw.get("reason");
            Object duration = raw.get("duration");
            return new PunishRule(
                    type,
                    reason != null ? reason.toString() : "Cheating",
                    duration != null ? duration.toString() : "1d",
                    minVl);
        }
    }

    private static final class CumulativeVl {
        double value;
        long lastDecayAt = System.currentTimeMillis();
    }

    /** +1 per Vulcan flag; decays 1 VL per minute. Not cleared on quit. */
    private int bumpCumulativeVl(UUID playerId) {
        CumulativeVl state = cumulativeVl.computeIfAbsent(playerId, id -> new CumulativeVl());
        synchronized (state) {
            long now = System.currentTimeMillis();
            double decayed = (now - state.lastDecayAt) / 60_000.0;
            state.value = Math.max(0, state.value - decayed);
            state.lastDecayAt = now;
            state.value += 1;
            return (int) Math.round(state.value);
        }
    }
}
