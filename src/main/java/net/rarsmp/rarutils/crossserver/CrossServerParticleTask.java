package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public final class CrossServerParticleTask extends BukkitRunnable {

    private static final int STEP = 3;
    private static final int Y_STEP = 4;
    private static final int VIEW_DISTANCE = 48;
    private static final int DENSITY = 1;
    private static final float SIZE = 1.0f;
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(255, 136, 0), SIZE);

    private final RarUtils plugin;

    public CrossServerParticleTask(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public void run() {
        CrossServerService service = plugin.getCrossServerService();
        if (service == null || !service.isBorderEnabled()) {
            return;
        }
        CrossServerService.BorderSettings border = service.borderSettings();
        if (!border.enabled()) {
            return;
        }
        World world = plugin.getServer().getWorld(border.worldName());
        if (world == null) {
            return;
        }

        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        double viewDistanceSq = (double) VIEW_DISTANCE * VIEW_DISTANCE;

        for (Player player : world.getPlayers()) {
            Location playerLoc = player.getLocation();
            double px = playerLoc.getX();
            double pz = playerLoc.getZ();

            spawnWall(player, world, border.minX(), border.minZ(), border.maxX(), border.minZ(),
                    true, px, pz, minY, maxY, viewDistanceSq);
            spawnWall(player, world, border.minX(), border.maxZ(), border.maxX(), border.maxZ(),
                    true, px, pz, minY, maxY, viewDistanceSq);
            spawnWall(player, world, border.minX(), border.minZ(), border.minX(), border.maxZ(),
                    false, px, pz, minY, maxY, viewDistanceSq);
            spawnWall(player, world, border.maxX(), border.minZ(), border.maxX(), border.maxZ(),
                    false, px, pz, minY, maxY, viewDistanceSq);
        }
    }

    private void spawnWall(Player player, World world, double x1, double z1, double x2, double z2,
                           boolean alongX, double px, double pz, int minY, int maxY, double viewDistanceSq) {
        if (alongX) {
            double z = z1;
            int start = (int) Math.floor(Math.min(x1, x2));
            int end = (int) Math.ceil(Math.max(x1, x2));
            for (int x = start; x <= end; x += STEP) {
                if (distanceSquared(px, pz, x + 0.5, z + 0.5) > viewDistanceSq) {
                    continue;
                }
                spawnColumn(player, x + 0.5, z + 0.5, minY, maxY);
            }
            return;
        }

        double x = x1;
        int start = (int) Math.floor(Math.min(z1, z2));
        int end = (int) Math.ceil(Math.max(z1, z2));
        for (int z = start; z <= end; z += STEP) {
            if (distanceSquared(px, pz, x + 0.5, z + 0.5) > viewDistanceSq) {
                continue;
            }
            spawnColumn(player, x + 0.5, z + 0.5, minY, maxY);
        }
    }

    private void spawnColumn(Player player, double x, double z, int minY, int maxY) {
        for (int y = minY; y <= maxY; y += Y_STEP) {
            player.spawnParticle(Particle.DUST, x, y + 0.5, z, DENSITY, 0, 0, 0, 0, DUST);
        }
    }

    private static double distanceSquared(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2;
        double dz = z1 - z2;
        return dx * dx + dz * dz;
    }
}
