package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

public final class GuardSpawnEffectListener implements Listener {

    private final RarUtils plugin;

    public GuardSpawnEffectListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        FileConfiguration config = plugin.getGuardConfig();
        if (!config.getBoolean("spawn-effect.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.getPlayerSettingsService() != null) {
            if (!plugin.getPlayerSettingsService().getBooleanOrDefault(player, "particles", true)) {
                return;
            }
            if (!plugin.getPlayerSettingsService().getBooleanOrDefault(player, "spawn-trail", true)) {
                return;
            }
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }

        Location to = event.getTo();
        GuardRegion region = guard.regionAt(to);
        int interval = Math.max(4, config.getInt("spawn-effect.interval-ticks", 8));

        if (region == null || !guard.settings(region.id()).spawnEffect()) {
            return;
        }
        if (player.getTicksLived() % interval != 0) {
            return;
        }

        Particle particle = Particle.valueOf(config.getString("spawn-effect.particle", "END_ROD"));
        double offsetY = config.getDouble("spawn-effect.offset-y", 0.2);
        int amount = Math.max(1, config.getInt("spawn-effect.amount", 2));
        player.getWorld().spawnParticle(
                particle,
                player.getLocation().add(0, offsetY, 0),
                amount,
                0.15, 0.05, 0.15,
                0.01);
    }
}
