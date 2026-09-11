package net.rarsmp.rarutils.vulcan;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight silent-aim heuristic layered on top of Vulcan integration.
 * Detects repeated "yaw snap + immediate perfect hit alignment" patterns.
 */
public final class SilentAimDetectorListener implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, AimState> states = new ConcurrentHashMap<>();

    public SilentAimDetectorListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration == null || !integration.enabled()) {
            return;
        }
        FileConfiguration config = integration.getConfig();
        if (!config.getBoolean("silent-aim.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.bypassesAnticheat(player) || event.getTo() == null) {
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        float yawDelta = Math.abs(wrapDegrees(to.getYaw() - from.getYaw()));
        float pitchDelta = Math.abs(to.getPitch() - from.getPitch());
        if (yawDelta < 0.01f && pitchDelta < 0.01f) {
            return;
        }

        AimState state = states.computeIfAbsent(player.getUniqueId(), ignored -> new AimState());
        long now = System.currentTimeMillis();
        state.lastMoveAt = now;

        float minSnapYaw = (float) config.getDouble("silent-aim.min-snap-yaw", 22.0);
        float maxSnapPitch = (float) config.getDouble("silent-aim.max-snap-pitch", 1.25);
        long snapWindowMs = Math.max(80L, config.getLong("silent-aim.snap-window-ms", 350L));
        double decayPerMove = Math.max(0.0, Math.min(2.0, config.getDouble("silent-aim.decay-per-move", 0.25)));

        state.buffer = Math.max(0.0, state.buffer - decayPerMove);
        if (yawDelta >= minSnapYaw && pitchDelta <= maxSnapPitch) {
            state.snapUntil = now + snapWindowMs;
            state.buffer += 1.0;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration == null || !integration.enabled()) {
            return;
        }
        FileConfiguration config = integration.getConfig();
        if (!config.getBoolean("silent-aim.enabled", true) || plugin.bypassesAnticheat(attacker)) {
            return;
        }

        AimState state = states.computeIfAbsent(attacker.getUniqueId(), ignored -> new AimState());
        long now = System.currentTimeMillis();
        if (now > state.snapUntil) {
            state.buffer = Math.max(0.0, state.buffer - 0.75);
            return;
        }

        double maxDistance = Math.max(2.5, config.getDouble("silent-aim.max-distance", 4.2));
        if (attacker.getLocation().distanceSquared(target.getLocation()) > maxDistance * maxDistance) {
            return;
        }

        Location eye = attacker.getEyeLocation();
        Location targetEye = target.getEyeLocation();
        Rotation expected = expectedRotation(eye.toVector(), targetEye.toVector());
        float yawError = Math.abs(wrapDegrees(eye.getYaw() - expected.yaw));
        float pitchError = Math.abs(eye.getPitch() - expected.pitch);

        float maxYawError = (float) config.getDouble("silent-aim.max-yaw-error", 2.35);
        float maxPitchError = (float) config.getDouble("silent-aim.max-pitch-error", 2.2);
        if (yawError <= maxYawError && pitchError <= maxPitchError) {
            state.buffer += Math.max(0.5, config.getDouble("silent-aim.hit-buffer-add", 1.5));
        } else {
            state.buffer = Math.max(0.0, state.buffer - 1.0);
        }

        double flagThreshold = Math.max(2.0, config.getDouble("silent-aim.flag-threshold", 6.0));
        if (state.buffer >= flagThreshold) {
            int vl = Math.max(1, (int) Math.round(config.getDouble("silent-aim.base-vl", 18.0) + state.buffer));
            long cooldownMs = Math.max(1000L, config.getLong("silent-aim.flag-cooldown-ms", 8000L));
            integration.handleCustomFlag(attacker, "SilentAim", vl, cooldownMs);
            state.buffer = Math.max(0.0, state.buffer * 0.55);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        states.remove(event.getPlayer().getUniqueId());
    }

    private static Rotation expectedRotation(Vector from, Vector to) {
        Vector diff = to.clone().subtract(from);
        double x = diff.getX();
        double y = diff.getY();
        double z = diff.getZ();
        double xz = Math.sqrt(x * x + z * z);
        float yaw = (float) Math.toDegrees(Math.atan2(-x, z));
        float pitch = (float) Math.toDegrees(-Math.atan2(y, xz));
        return new Rotation(yaw, pitch);
    }

    private static float wrapDegrees(float angle) {
        float wrapped = angle % 360.0f;
        if (wrapped >= 180.0f) wrapped -= 360.0f;
        if (wrapped < -180.0f) wrapped += 360.0f;
        return wrapped;
    }

    private static final class AimState {
        long lastMoveAt;
        long snapUntil;
        double buffer;
    }

    private record Rotation(float yaw, float pitch) {
    }
}
