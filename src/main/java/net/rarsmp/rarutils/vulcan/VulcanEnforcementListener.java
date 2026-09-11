package net.rarsmp.rarutils.vulcan;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class VulcanEnforcementListener implements Listener {

    private final RarUtils plugin;

    public VulcanEnforcementListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration == null || !integration.enabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.bypassesAnticheat(player)) {
            return;
        }
        VulcanIntegrationService.EnforcementState state = integration.enforcementState(player.getUniqueId());
        if (state == null || System.currentTimeMillis() > state.movementUntil) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ())) {
            return;
        }
        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double dz = to.getZ() - from.getZ();
        if (dx * dx + dy * dy + dz * dz < 0.01) {
            return;
        }
        Location safe = state.safeLocation != null ? state.safeLocation : from;
        event.setTo(safe.clone());
        player.teleport(safe);
        FileConfiguration config = integration.getConfig();
        String body = config.getString("messages.enforce-setback.message", "");
        if (body != null && !body.isBlank()) {
            String prefix = TextUtil.normalizePrefix(config.getString("prefix", ""));
            player.sendActionBar(TextUtil.parse(MessageUtil.format(prefix, body)));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration == null || !integration.enabled()) {
            return;
        }
        if (plugin.bypassesAnticheat(player)) {
            return;
        }
        VulcanIntegrationService.EnforcementState state = integration.enforcementState(player.getUniqueId());
        if (state == null || System.currentTimeMillis() > state.combatUntil) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        VulcanIntegrationService integration = plugin.getVulcanIntegrationService();
        if (integration != null) {
            integration.clearPlayer(event.getPlayer().getUniqueId());
        }
    }
}
