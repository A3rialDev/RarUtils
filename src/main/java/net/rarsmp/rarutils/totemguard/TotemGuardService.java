package net.rarsmp.rarutils.totemguard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishmentManager;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Native AutoTotem detection inspired by TotemGuard (github.com/Bram1903/TotemGuard).
 * Measures totem-pop → re-totem timings and their statistical consistency; feeds
 * /sus and the RarUtils punishment system.
 */
public final class TotemGuardService {

    private static final UUID CONSOLE_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final int SAMPLE_WINDOW = 8;

    static final class State {
        volatile long popAt;
        volatile long inventoryClosedAt;
        final Deque<Long> deltas = new ArrayDeque<>();
        volatile double vl;
        volatile long lastDecayAt = System.currentTimeMillis();
        volatile long lastPunishAt;
    }

    private final RarUtils plugin;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private FileConfiguration config;

    public TotemGuardService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/totemguard.yml");
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean enabled() {
        return plugin.getFeatureManager().isEnabled("totem-guard")
                && config.getBoolean("enabled", true);
    }

    public boolean exempt(Player player) {
        if (player == null) {
            return true;
        }
        String bypass = config.getString("bypass-permission", "rarutils.totemguard.bypass");
        if (player.hasPermission(bypass)) {
            return true;
        }
        String geyserPrefix = config.getString("geyser-prefix", ".");
        return geyserPrefix != null && !geyserPrefix.isEmpty() && player.getName().startsWith(geyserPrefix);
    }

    State state(UUID uuid) {
        return states.computeIfAbsent(uuid, ignored -> new State());
    }

    public void clearPlayer(UUID uuid) {
        states.remove(uuid);
    }

    public void onTotemPop(Player player) {
        state(player.getUniqueId()).popAt = System.currentTimeMillis();
    }

    public void onInventoryClose(Player player) {
        state(player.getUniqueId()).inventoryClosedAt = System.currentTimeMillis();
    }

    /** Totem returned to the offhand via an inventory click. */
    public void onRetotem(Player player, boolean viaSwapKey) {
        if (!enabled() || exempt(player)) {
            return;
        }
        long now = System.currentTimeMillis();
        State state = state(player.getUniqueId());
        decay(state, now);

        long pop = state.popAt;
        if (pop <= 0) {
            return;
        }
        state.popAt = 0;
        long delta = now - pop;
        if (config.getBoolean("ping-compensation", true)) {
            delta = Math.max(0, delta - player.getPing());
        }
        if (delta > 5000) {
            return;
        }

        if (viaSwapKey) {
            checkThreshold(player, state, "swap-sequence", delta, "Swap", delta + "ms after pop");
            return;
        }

        synchronized (state.deltas) {
            state.deltas.addLast(delta);
            while (state.deltas.size() > SAMPLE_WINDOW) {
                state.deltas.removeFirst();
            }
        }

        checkThreshold(player, state, "packet-sequence", delta, "D", delta + "ms re-totem sequence");
        checkThreshold(player, state, "retotem-time", delta, "A", delta + "ms re-totem");
        checkInventoryClose(player, state, now);
        checkConsistency(player, state);
    }

    private void checkThreshold(Player player, State state, String key, long delta, String check, String detail) {
        if (!config.getBoolean("checks." + key + ".enabled", true)) {
            return;
        }
        long min = config.getLong("checks." + key + ".min-ms", 100);
        if (delta < min) {
            flag(player, state, check, config.getInt("checks." + key + ".vl", 2), detail);
        }
    }

    private void checkInventoryClose(Player player, State state, long now) {
        if (!config.getBoolean("checks.inventory-close.enabled", true)) {
            return;
        }
        long closedAt = state.inventoryClosedAt;
        long window = config.getLong("checks.inventory-close.window-ms", 50);
        if (closedAt > 0 && now - closedAt >= 0 && now - closedAt < window) {
            flag(player, state, "F", config.getInt("checks.inventory-close.vl", 4),
                    "click " + (now - closedAt) + "ms after inventory close");
        }
    }

    private void checkConsistency(Player player, State state) {
        long[] samples;
        synchronized (state.deltas) {
            samples = state.deltas.stream().mapToLong(Long::longValue).toArray();
        }
        int minSamples = config.getInt("checks.low-standard-deviation.min-samples", 4);
        if (samples.length < minSamples) {
            return;
        }
        double mean = 0;
        for (long sample : samples) {
            mean += sample;
        }
        mean /= samples.length;
        double variance = 0;
        for (long sample : samples) {
            variance += (sample - mean) * (sample - mean);
        }
        double sd = Math.sqrt(variance / samples.length);

        if (config.getBoolean("checks.low-standard-deviation.enabled", true)
                && sd < config.getDouble("checks.low-standard-deviation.max-deviation-ms", 20)) {
            flag(player, state, "B", config.getInt("checks.low-standard-deviation.vl", 3),
                    String.format("SD %.1fms over %d totems", sd, samples.length));
            synchronized (state.deltas) {
                state.deltas.clear();
            }
            return;
        }

        if (config.getBoolean("checks.low-outlier.enabled", true)
                && samples.length >= config.getInt("checks.low-outlier.min-samples", 4)) {
            long fastest = Long.MAX_VALUE;
            for (long sample : samples) {
                fastest = Math.min(fastest, sample);
            }
            long min = config.getLong("checks.low-outlier.min-ms", 120);
            double avg = mean;
            if (fastest < min && avg < min * 2) {
                flag(player, state, "E", config.getInt("checks.low-outlier.vl", 2),
                        "fastest " + fastest + "ms, avg " + Math.round(avg) + "ms");
                synchronized (state.deltas) {
                    state.deltas.clear();
                }
            }
        }
    }

    private void decay(State state, long now) {
        long interval = Math.max(5, config.getLong("vl-decay.interval-seconds", 30)) * 1000L;
        long elapsed = now - state.lastDecayAt;
        if (elapsed < interval) {
            return;
        }
        double amount = config.getDouble("vl-decay.amount", 1);
        state.vl = Math.max(0, state.vl - amount * (elapsed / (double) interval));
        state.lastDecayAt = now;
    }

    private void flag(Player player, State state, String check, int weight, String detail) {
        state.vl += weight;
        int vl = (int) Math.round(state.vl);
        plugin.getLogger().info("[TotemGuard] " + player.getName() + " failed AutoTotem" + check
                + " (" + detail + ") VL=" + vl);

        if (config.getBoolean("flag-sus", true) && plugin.getSuspicionService() != null) {
            plugin.getSuspicionService().flagSilent(player, "AutoTotem" + check + " — " + detail);
        }
        alertStaff(player, check, detail, vl);
        punishIfNeeded(player, state, vl);
    }

    private void alertStaff(Player player, String check, String detail, int vl) {
        if (!config.getBoolean("alerts.enabled", true)) {
            return;
        }
        String permission = config.getString("alerts.permission", "rarutils.totemguard.notify");
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", "&#FF0000&lANTICHEAT &#888888▶"));
        String body = config.getString("alerts.message",
                        "{prefix} &f{player} &7failed &#FF0000AutoTotem{check} &7({detail}&7) &7[&#FF0000{vl}&7]")
                .replace("{prefix}", prefix)
                .replace("{player}", player.getName())
                .replace("{check}", check)
                .replace("{detail}", detail)
                .replace("{vl}", String.valueOf(vl));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.hasPermission(permission)) {
                viewer.sendMessage(TextUtil.parse(body));
            }
        }
    }

    private void punishIfNeeded(Player player, State state, int vl) {
        if (!config.getBoolean("auto-punish.enabled", true)) {
            return;
        }
        long cooldown = config.getLong("auto-punish.cooldown-ms", 120000);
        long now = System.currentTimeMillis();
        if (now - state.lastPunishAt < cooldown) {
            return;
        }
        PunishmentManager manager = plugin.getPunishmentManager();
        if (manager == null) {
            return;
        }
        String staffName = config.getString("auto-punish.staff-name", "Anticheat");

        int banVl = config.getInt("auto-punish.ban.min-vl", 24);
        int kickVl = config.getInt("auto-punish.kick.min-vl", 12);
        if (banVl > 0 && vl >= banVl) {
            state.lastPunishAt = now;
            String reason = config.getString("auto-punish.ban.reason", "AutoTotem (unfair advantage)");
            long expiresAt = Punishment.parseDuration(config.getString("auto-punish.ban.duration", "7d"));
            Bukkit.getScheduler().runTask(plugin, () -> manager.issue(player.getUniqueId(), player.getName(),
                    PunishType.BAN, reason, CONSOLE_UUID, staffName, expiresAt));
        } else if (kickVl > 0 && vl >= kickVl) {
            state.lastPunishAt = now;
            String reason = config.getString("auto-punish.kick.reason", "Suspicious totem usage");
            Bukkit.getScheduler().runTask(plugin, () -> manager.issue(player.getUniqueId(), player.getName(),
                    PunishType.KICK, reason, CONSOLE_UUID, staffName, -1L));
        }
    }
}
