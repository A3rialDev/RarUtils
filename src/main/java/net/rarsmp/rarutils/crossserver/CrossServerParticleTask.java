package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public final class CrossServerParticleTask extends BukkitRunnable {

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

        FileConfiguration config = service.getConfig();
        if (!config.getBoolean("particles.enabled", true)) {
            return;
        }
        int step = Math.max(1, config.getInt("particles.step", 3));
        int yStep = Math.max(1, config.getInt("particles.y-step", 4));
        int viewDistance = Math.max(8, config.getInt("particles.view-distance", 48));
        float size = (float) config.getDouble("particles.size", 1.0);
        int density = Math.max(1, config.getInt("particles.density", 1));
        int r = config.getInt("particles.color-r", 255);
        int g = config.getInt("particles.color-g", 136);
        int b = config.getInt("particles.color-b", 0);
        Particle.DustOptions dust = new Particle.DustOptions(org.bukkit.Color.fromRGB(r, g, b), size);

        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        double viewDistanceSq = (double) viewDistance * viewDistance;

        for (Player player : world.getPlayers()) {
            Location playerLoc = player.getLocation();
            double px = playerLoc.getX();
            double pz = playerLoc.getZ();

            spawnWall(player, world, border.minX(), border.minZ(), border.maxX(), border.minZ(),
                    true, px, pz, step, yStep, minY, maxY, viewDistanceSq, density, dust);
            spawnWall(player, world, border.minX(), border.maxZ(), border.maxX(), border.maxZ(),
                    true, px, pz, step, yStep, minY, maxY, viewDistanceSq, density, dust);
            spawnWall(player, world, border.minX(), border.minZ(), border.minX(), border.maxZ(),
                    false, px, pz, step, yStep, minY, maxY, viewDistanceSq, density, dust);
            spawnWall(player, world, border.maxX(), border.minZ(), border.maxX(), border.maxZ(),
                    false, px, pz, step, yStep, minY, maxY, viewDistanceSq, density, dust);
        }
    }

    private void spawnWall(Player player, World world, double x1, double z1, double x2, double z2,
                           boolean alongX, double px, double pz, int step, int yStep,
                           int minY, int maxY, double viewDistanceSq, int density, Particle.DustOptions dust) {
        if (alongX) {
            double z = z1;
            int start = (int) Math.floor(Math.min(x1, x2));
            int end = (int) Math.ceil(Math.max(x1, x2));
            for (int x = start; x <= end; x += step) {
                if (distanceSquared(px, pz, x + 0.5, z + 0.5) > viewDistanceSq) {
                    continue;
                }
                spawnColumn(player, x + 0.5, z + 0.5, minY, maxY, yStep, density, dust);
            }
            return;
        }

        double x = x1;
        int start = (int) Math.floor(Math.min(z1, z2));
        int end = (int) Math.ceil(Math.max(z1, z2));
        for (int z = start; z <= end; z += step) {
            if (distanceSquared(px, pz, x + 0.5, z + 0.5) > viewDistanceSq) {
                continue;
            }
            spawnColumn(player, x + 0.5, z + 0.5, minY, maxY, yStep, density, dust);
        }
    }

    private void spawnColumn(Player player, double x, double z, int minY, int maxY, int yStep,
                             int density, Particle.DustOptions dust) {
        for (int y = minY; y <= maxY; y += yStep) {
            player.spawnParticle(Particle.DUST, x, y + 0.5, z, density, 0, 0, 0, 0, dust);
        }
    }

    private static double distanceSquared(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2;
        double dz = z1 - z2;
        return dx * dx + dz * dz;
    }
}
