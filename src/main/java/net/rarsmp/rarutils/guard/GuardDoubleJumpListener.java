package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.util.Vector;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GuardDoubleJumpListener implements Listener {

    private final RarUtils plugin;
    private final Set<UUID> flightManaged = ConcurrentHashMap.newKeySet();
    private final Set<UUID> usedDoubleJump = ConcurrentHashMap.newKeySet();
    private final java.util.Map<UUID, Long> fallProtectionUntilMs = new ConcurrentHashMap<>();

    public GuardDoubleJumpListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean shouldBypassFlyEnforcer(Player player) {
        return flightManaged.contains(player.getUniqueId()) && canUseDoubleJump(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        Player player = event.getPlayer();
        if (!canUseDoubleJump(player)) {
            clearFlight(player);
            return;
        }

        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            clearFlight(player);
            return;
        }

        GuardRegion region = guard.doubleJumpRegionAt(event.getTo());
        if (region == null) {
            clearFlight(player);
            return;
        }
        if (!guard.settings(region.id()).islandFallProtection()) {
            fallProtectionUntilMs.remove(player.getUniqueId());
        }

        if (player.isOnGround()) {
            usedDoubleJump.remove(player.getUniqueId());
            fallProtectionUntilMs.remove(player.getUniqueId());
            enableFlight(player);
            return;
        }

        UUID uuid = player.getUniqueId();
        if (usedDoubleJump.contains(uuid)) {
            if (player.getAllowFlight() || player.isFlying()) {
                player.setFlying(false);
                player.setAllowFlight(false);
            }
            flightManaged.remove(uuid);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!canUseDoubleJump(player)) {
            return;
        }
        if (player.isOnGround() || usedDoubleJump.contains(player.getUniqueId())) {
            return;
        }

        GuardService guard = plugin.getGuardService();
        GuardRegion region = guard != null ? guard.doubleJumpRegionAt(player.getLocation()) : null;
        if (region == null) {
            return;
        }

        event.setCancelled(true);
        player.setFlying(false);
        player.setAllowFlight(false);
        flightManaged.remove(player.getUniqueId());
        usedDoubleJump.add(player.getUniqueId());

        FileConfiguration config = plugin.getGuardConfig();
        double vertical = config.getDouble("double-jump.vertical", 0.55D);
        double forward = config.getDouble("double-jump.forward", 1.15D);

        Vector direction = player.getLocation().getDirection();
        Vector velocity = new Vector(direction.getX(), 0.0D, direction.getZ());
        if (velocity.lengthSquared() < 0.0001D) {
            velocity = new Vector(0, 0, 1);
        } else {
            velocity.normalize();
        }
        velocity.multiply(forward);
        velocity.setY(vertical);
        player.setVelocity(velocity);
        if (guard.settings(region.id()).islandFallProtection()) {
        // Temporary protection for the island launch drop only.
        long protectionMs = Math.max(1000L,
                (long) (config.getDouble("double-jump.fall-protection-seconds", 6.0D) * 1000L));
        fallProtectionUntilMs.put(player.getUniqueId(), System.currentTimeMillis() + protectionMs);
        } else {
            fallProtectionUntilMs.remove(player.getUniqueId());
        }

        float volume = (float) config.getDouble("double-jump.sound.volume", 0.85D);
        float pitch = (float) config.getDouble("double-jump.sound.pitch", 1.0D);
        player.playSound(player.getLocation(), Sound.ENTITY_SLIME_JUMP, volume, pitch);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        flightManaged.remove(uuid);
        usedDoubleJump.remove(uuid);
        fallProtectionUntilMs.remove(uuid);
    }

    public boolean consumeFallProtection(Player player) {
        if (player == null) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        Long until = fallProtectionUntilMs.get(uuid);
        if (until == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now > until) {
            fallProtectionUntilMs.remove(uuid);
            return false;
        }
        fallProtectionUntilMs.remove(uuid);
        return true;
    }

    private boolean canUseDoubleJump(Player player) {
        GameMode mode = player.getGameMode();
        return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
    }

    private void enableFlight(Player player) {
        if (player.getAllowFlight()) {
            flightManaged.add(player.getUniqueId());
            return;
        }
        player.setAllowFlight(true);
        flightManaged.add(player.getUniqueId());
    }

    private void clearFlight(Player player) {
        usedDoubleJump.remove(player.getUniqueId());
        if (!flightManaged.remove(player.getUniqueId())) {
            return;
        }
        if (canUseDoubleJump(player)) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }
}
