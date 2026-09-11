package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PortalZoneTeleportService {

    private final RarUtils plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Set<UUID> insideZone = new HashSet<>();
    private final Map<UUID, PortalCommandType> activeCommand = new HashMap<>();

    public PortalZoneTeleportService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void handleEnter(Player player, PortalZone zone) {
        if (player == null || zone == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (insideZone.contains(uuid)) {
            return;
        }
        insideZone.add(uuid);

        PortalZoneService service = plugin.getPortalZoneService();
        if (service == null) {
            return;
        }
        PortalZoneSettings settings = service.settings(zone.id());
        if (settings == null || settings.command().isBlank()) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "no-command");
            return;
        }
        if (isOnCooldown(uuid)) {
            return;
        }
        if (plugin.getTeleportLockService().isTeleporting(player)) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "already-teleporting");
            return;
        }

        boolean instant = !settings.countdownEnabled();
        PortalCommandType commandType = PortalCommandType.fromCommand(settings.command());
        if (commandType != null) {
            activeCommand.put(uuid, commandType);
        }
        PortalZoneCommandDispatcher.dispatch(plugin, player, settings.command(), instant);
        applyCooldown(uuid);
    }

    public void handleLeave(Player player) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        insideZone.remove(uuid);
        PortalCommandType commandType = activeCommand.remove(uuid);
        if (commandType == null) {
            return;
        }
        switch (commandType) {
            case WARP -> {
                if (plugin.getWarpTeleportService() != null
                        && plugin.getWarpTeleportService().isTeleporting(player)) {
                    plugin.getWarpTeleportService().cancelTeleport(player, true);
                }
            }
            case RTP -> {
                if (plugin.getRtpTeleportService() != null
                        && plugin.getRtpTeleportService().isTeleporting(player)) {
                    plugin.getRtpTeleportService().cancelTeleport(player, true);
                }
            }
            case AFK -> {
                if (plugin.getAfkTeleportService() != null
                        && plugin.getAfkTeleportService().isTeleporting(player)) {
                    plugin.getAfkTeleportService().cancelTeleport(player, true);
                }
            }
        }
    }

    public void handleMove(Player player, Location to) {
        // Delegated teleports handle movement cancellation in their own services.
    }

    public void cancelTeleport(Player player, boolean moved) {
        if (player != null) {
            if (moved) {
                insideZone.remove(player.getUniqueId());
            }
            activeCommand.remove(player.getUniqueId());
        }
    }

    public boolean isTeleporting(Player player) {
        return false;
    }

    public void shutdown() {
        insideZone.clear();
        cooldowns.clear();
        activeCommand.clear();
    }

    private boolean isOnCooldown(UUID uuid) {
        Long until = cooldowns.get(uuid);
        return until != null && until > System.currentTimeMillis();
    }

    private void applyCooldown(UUID uuid) {
        int seconds = Math.max(0, plugin.getPortalZonesConfig().getInt("teleport.cooldown-seconds", 3));
        if (seconds <= 0) {
            return;
        }
        cooldowns.put(uuid, System.currentTimeMillis() + seconds * 1000L);
    }
}
