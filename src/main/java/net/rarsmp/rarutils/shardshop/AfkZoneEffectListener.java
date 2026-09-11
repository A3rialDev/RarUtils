package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;

public final class AfkZoneEffectListener implements Listener {

    private final RarUtils plugin;

    public AfkZoneEffectListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition()) {
            return;
        }
        FileConfiguration config = plugin.getShardshopConfig();
        if (!config.getBoolean("afk-zone.move-effect.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        AfkZoneService zoneService = plugin.getAfkZoneService();
        if (zoneService == null || !zoneService.isInAfkZone(player)) {
            return;
        }

        int interval = Math.max(4, config.getInt("afk-zone.move-effect.interval-ticks", 8));
        if (player.getTicksLived() % interval != 0) {
            return;
        }

        Location loc = player.getLocation().add(0, config.getDouble("afk-zone.move-effect.offset-y", 0.2), 0);
        int amount = Math.max(1, config.getInt("afk-zone.move-effect.amount", 2));
        Particle.DustOptions dust = new Particle.DustOptions(
                Color.fromRGB(0xB3, 0x47, 0xFF),
                (float) config.getDouble("afk-zone.move-effect.dust-size", 1.0));
        player.getWorld().spawnParticle(
                Particle.DUST,
                loc,
                amount,
                0.15, 0.05, 0.15,
                0.0,
                dust);
    }
}
