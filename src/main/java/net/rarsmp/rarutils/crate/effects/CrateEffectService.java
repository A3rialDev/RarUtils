package net.rarsmp.rarutils.crate.effects;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crate.CrateSystem;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CrateEffectService {

    private final RarUtils plugin;
    private int auraTaskId = -1;
    private final Map<UUID, BukkitTask> animationTasks = new ConcurrentHashMap<>();
    private final Map<UUID, List<Entity>> animationEntities = new ConcurrentHashMap<>();

    public CrateEffectService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        FileConfiguration config = plugin.getCrateSystem() != null ? plugin.getCrateSystem().getConfig() : null;
        int interval = config == null ? 10 : Math.max(4, config.getInt("settings.effects.aura-task-interval-ticks", 10));
        auraTaskId = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAuras, interval, interval).getTaskId();
    }

    public void stop() {
        if (auraTaskId != -1) {
            Bukkit.getScheduler().cancelTask(auraTaskId);
            auraTaskId = -1;
        }
        for (UUID uuid : new ArrayList<>(animationTasks.keySet())) {
            cancelAnimation(uuid);
        }
    }

    public void playPurchaseAnimation(Player player, String crateId, ItemStack reward, Location crateLocation,
                                      CrateEffectsSettings effects) {
        if (player == null || effects == null || !effects.isAnimationEnabled()
                || reward == null || crateLocation == null || crateLocation.getWorld() == null) {
            return;
        }
        cancelAnimation(player.getUniqueId());

        World world = crateLocation.getWorld();
        Location base = crateLocation.clone().add(0.5, 1.05, 0.5);
        ItemDisplay display = world.spawn(base, ItemDisplay.class, entity -> {
            entity.setItemStack(reward.clone());
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setGravity(false);
            entity.setPersistent(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setInterpolationDelay(0);
            entity.setInterpolationDuration(2);
            entity.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(0.65f, 0.65f, 0.65f),
                    new AxisAngle4f(0, 0, 0, 1)
            ));
        });

        List<Entity> entities = new ArrayList<>();
        entities.add(display);
        animationEntities.put(player.getUniqueId(), entities);

        int duration = effects.getAnimationDurationTicks();
        double floatHeight = effects.getAnimationFloatHeight();
        Location start = base.clone();
        Color accent = effects.toBukkitColor();
        player.playSound(base, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.55f, 1.35f);

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int tick = 0;

            @Override
            public void run() {
                if (!display.isValid() || !player.isOnline()) {
                    cancelAnimation(player.getUniqueId());
                    return;
                }
                if (tick >= duration) {
                    finishAnimation(player, world, display.getLocation(), accent);
                    cancelAnimation(player.getUniqueId());
                    return;
                }

                double progress = tick / (double) duration;
                double eased = easeOutCubic(progress);
                double rise = eased * floatHeight;
                double bob = Math.sin(tick * 0.22) * 0.07 * (1.0 - progress * 0.35);
                Location next = start.clone().add(0, rise + bob, 0);
                display.teleport(next);

                float spin = tick * 0.14f;
                float scale = 0.62f + 0.08f * (float) Math.sin(tick * 0.28);
                if (progress > 0.82) {
                    float fade = (float) ((1.0 - progress) / 0.18);
                    scale *= Math.max(0.35f, fade);
                }
                display.setTransformation(new Transformation(
                        new Vector3f(0, 0, 0),
                        new AxisAngle4f(spin, 0, 1, 0),
                        new Vector3f(scale, scale, scale),
                        new AxisAngle4f(0, 0, 0, 1)
                ));

                if (tick % 2 == 0) {
                    spawnRingParticles(world, next, accent, tick, progress);
                }
                if (tick % 8 == 0 && progress < 0.85) {
                    player.playSound(next, Sound.BLOCK_NOTE_BLOCK_HAT, 0.18f, 1.6f + (tick % 16) * 0.02f);
                }

                tick++;
            }
        }, 0L, 1L);
        animationTasks.put(player.getUniqueId(), task);
    }

    private void finishAnimation(Player player, World world, Location center, Color accent) {
        Particle.DustOptions dust = new Particle.DustOptions(accent, 1.2f);
        world.spawnParticle(Particle.DUST, center, 10, 0.25, 0.25, 0.25, 0.0, dust);
        world.spawnParticle(Particle.END_ROD, center, 4, 0.15, 0.15, 0.15, 0.02);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 3, 0.2, 0.2, 0.2, 0.04);
        player.playSound(center, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.5f);
    }

    private static void spawnRingParticles(World world, Location center, Color accent, int tick, double progress) {
        double radius = 0.45 + progress * 0.15;
        double angle = tick * 0.32;
        Particle.DustOptions dust = new Particle.DustOptions(accent, 0.95f);
        for (int i = 0; i < 3; i++) {
            double a = angle + (Math.PI * 2 * i / 3);
            Location point = center.clone().add(Math.cos(a) * radius, -0.05 + Math.sin(tick * 0.18 + i) * 0.04, Math.sin(a) * radius);
            world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, dust);
        }
        if (tick % 4 == 0) {
            world.spawnParticle(Particle.ENCHANT, center, 2, 0.2, 0.15, 0.2, 0.4);
        }
    }

    private static double easeOutCubic(double t) {
        return 1.0 - Math.pow(1.0 - t, 3.0);
    }

    public void cancelAnimation(UUID playerId) {
        if (playerId == null) {
            return;
        }
        BukkitTask task = animationTasks.remove(playerId);
        if (task != null) {
            task.cancel();
        }
        List<Entity> entities = animationEntities.remove(playerId);
        if (entities != null) {
            for (Entity entity : entities) {
                if (entity != null && entity.isValid()) {
                    entity.remove();
                }
            }
        }
    }

    private void tickAuras() {
        CrateSystem crates = plugin.getCrateSystem();
        if (crates == null) {
            return;
        }
        crates.forEachLocatedCrate((location, effects) -> {
            if (!effects.isAuraEnabled()) {
                return;
            }
            World world = location.getWorld();
            if (world == null || !hasNearbyViewer(world, location, 48)) {
                return;
            }
            spawnAura(world, location, effects);
        });
    }

    private void spawnAura(World world, Location blockLocation, CrateEffectsSettings effects) {
        Location center = blockLocation.clone().add(0.5, effects.getAuraHeight(), 0.5);
        Particle particle = parseParticle(effects.getAuraParticle());
        double spread = effects.getAuraSpread();
        int amount = effects.getAuraAmount();
        long time = world.getFullTime();
        double orbit = (time % 40) / 40.0 * Math.PI * 2;
        try {
            if (particle == Particle.DUST) {
                Particle.DustOptions dust = new Particle.DustOptions(effects.toBukkitColor(), 1.1f);
                world.spawnParticle(Particle.DUST, center, amount, spread, spread * 0.6, spread, 0.0, dust);
                Location orbitPoint = center.clone().add(Math.cos(orbit) * spread * 1.4, 0.05, Math.sin(orbit) * spread * 1.4);
                world.spawnParticle(Particle.DUST, orbitPoint, 1, 0, 0, 0, 0, dust);
                return;
            }
            world.spawnParticle(particle, center, amount, spread, spread * 0.6, spread, 0.01);
        } catch (IllegalArgumentException ex) {
            Particle.DustOptions dust = new Particle.DustOptions(effects.toBukkitColor(), 1.1f);
            world.spawnParticle(Particle.DUST, center, amount, spread, spread * 0.6, spread, 0.0, dust);
        }
    }

    private static Particle parseParticle(String name) {
        if (name == null || name.isBlank()) {
            return Particle.DUST;
        }
        try {
            return Particle.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Particle.DUST;
        }
    }

    private static boolean hasNearbyViewer(World world, Location location, double radius) {
        double radiusSq = radius * radius;
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(location) <= radiusSq) {
                return true;
            }
        }
        return false;
    }
}
