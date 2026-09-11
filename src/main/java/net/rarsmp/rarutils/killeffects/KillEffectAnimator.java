package net.rarsmp.rarutils.killeffects;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Plays a kill-effect particle animation at the victim's death location.
 * Every animation is tinted with the effect's configured color so no two
 * effects look alike. All effects are purely cosmetic — no entities, damage,
 * knockback, or fire are produced.
 */
public final class KillEffectAnimator {

    private final RarUtils plugin;

    public KillEffectAnimator(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void play(KillEffectDefinition effect, Location deathLocation) {
        if (effect == null || deathLocation == null || deathLocation.getWorld() == null) {
            return;
        }
        World world = deathLocation.getWorld();
        Location center = deathLocation.clone().add(0, 1.0, 0);
        Color color = effect.color() != null ? effect.color() : Color.WHITE;
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.2f);

        playSound(effect, world, center);

        switch (effect.animation()) {
            case "smoke" -> smoke(world, center);
            case "blood" -> blood(world, center, dust);
            case "flame" -> flame(world, center);
            case "lightning" -> lightning(world, center, dust);
            case "explosion" -> explosion(world, center, dust);
            case "soul" -> soul(world, center);
            case "slash" -> slash(world, center, dust);
            case "spiral" -> spiral(world, center, dust);
            case "vortex" -> vortex(world, center, dust);
            case "nova" -> nova(world, center, dust);
            case "firework" -> firework(world, center, dust);
            case "galaxy" -> galaxy(world, center, dust);
            case "totem" -> totem(world, center);
            case "embers" -> embers(world, center, dust);
            case "venom" -> venom(world, center, dust);
            case "shadow" -> shadow(world, center, dust);
            case "frost" -> frost(world, center, dust);
            case "static" -> staticShock(world, center, dust);
            case "inferno" -> inferno(world, center, dust);
            case "comet" -> comet(world, center, dust);
            case "abyss" -> abyss(world, center, dust);
            case "prism" -> prism(world, center);
            case "radiant" -> radiant(world, center, dust);
            case "hearts" -> hearts(world, center, dust);
            case "notes" -> notes(world, center);
            case "warp" -> warp(world, center, dust);
            case "dragon" -> dragon(world, center, dust);
            default -> spark(world, center, dust);
        }
    }

    private void playSound(KillEffectDefinition effect, World world, Location center) {
        String raw = effect.sound();
        if (raw == null || raw.isBlank()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            world.playSound(center, sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
    }

    // ---- basic tier -------------------------------------------------------

    private void spark(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.DUST, center, 20, 0.4, 0.5, 0.4, 0.0, dust);
        world.spawnParticle(Particle.CRIT, center, 12, 0.4, 0.4, 0.4, 0.15);
    }

    private void smoke(World world, Location center) {
        world.spawnParticle(Particle.LARGE_SMOKE, center, 25, 0.4, 0.5, 0.4, 0.02);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, center, 8, 0.2, 0.3, 0.2, 0.01);
    }

    private void blood(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.DUST, center, 40, 0.5, 0.4, 0.5, 0.0, dust);
        world.spawnParticle(Particle.BLOCK, center, 30, 0.4, 0.4, 0.4, 0.1,
                org.bukkit.Material.REDSTONE_BLOCK.createBlockData());
    }

    private void flame(World world, Location center) {
        for (int i = 0; i < 12; i++) {
            double angle = (Math.PI * 2 / 12) * i;
            Location point = center.clone().add(Math.cos(angle) * 0.8, 0, Math.sin(angle) * 0.8);
            world.spawnParticle(Particle.FLAME, point, 3, 0.05, 0.1, 0.05, 0.01);
        }
        world.spawnParticle(Particle.LAVA, center, 6, 0.3, 0.2, 0.3, 0.0);
    }

    /** Rising shower of glowing embers drifting upward, tinted to the effect color. */
    private void embers(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone().subtract(0, 0.6, 0);
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 18 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < 4; i++) {
                    Location point = base.clone().add(
                            random.nextDouble(-0.6, 0.6),
                            tick * 0.10 + random.nextDouble(0.2),
                            random.nextDouble(-0.6, 0.6));
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                }
                world.spawnParticle(Particle.LAVA, base.clone().add(0, 0.2, 0), 1, 0.25, 0.1, 0.25, 0.0);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Toxic splash: green droplets rain down out of a poison cloud. */
    private void venom(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.SNEEZE, center.clone().add(0, 0.6, 0), 25, 0.5, 0.2, 0.5, 0.02);
        world.spawnParticle(Particle.DUST, center, 30, 0.5, 0.4, 0.5, 0.0, dust);
        world.spawnParticle(Particle.ITEM_SLIME, center, 18, 0.4, 0.4, 0.4, 0.0);
    }

    /** Darkness implodes inward, then snuffs out in a puff of ink. */
    private void shadow(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 14 || base.getWorld() == null) {
                    if (base.getWorld() != null) {
                        world.spawnParticle(Particle.SQUID_INK, base, 20, 0.2, 0.3, 0.2, 0.05);
                    }
                    cancel();
                    return;
                }
                double radius = 1.5 - tick * 0.1;
                for (int i = 0; i < 8; i++) {
                    double angle = tick * 0.4 + (Math.PI * 2 / 8) * i;
                    Location point = base.clone().add(Math.cos(angle) * radius, 0.3, Math.sin(angle) * radius);
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                    world.spawnParticle(Particle.SMOKE, point, 1, 0.0, 0.0, 0.0, 0.0);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Flurry of hearts bursting outward with a pink dust puff. */
    private void hearts(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.HEART, center.clone().add(0, 0.4, 0), 10, 0.5, 0.4, 0.5);
        world.spawnParticle(Particle.DUST, center, 30, 0.5, 0.5, 0.5, 0.0, dust);
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 10 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                world.spawnParticle(Particle.HEART, base.clone().add(0, 0.3 + tick * 0.08, 0), 1, 0.4, 0.1, 0.4);
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    // ---- mid tier ---------------------------------------------------------

    private void lightning(World world, Location center, Particle.DustOptions dust) {
        world.strikeLightningEffect(center);
        world.spawnParticle(Particle.DUST, center, 30, 0.3, 1.0, 0.3, 0.0, dust);
        world.spawnParticle(Particle.ELECTRIC_SPARK, center, 25, 0.4, 0.8, 0.4, 0.1);
    }

    /** Crackling static: spark bursts arcing around the body — no sky bolt. */
    private void staticShock(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 12 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                ThreadLocalRandom random = ThreadLocalRandom.current();
                Location arc = base.clone().add(
                        random.nextDouble(-0.7, 0.7),
                        random.nextDouble(0.0, 1.4),
                        random.nextDouble(-0.7, 0.7));
                world.spawnParticle(Particle.ELECTRIC_SPARK, arc, 6, 0.1, 0.1, 0.1, 0.15);
                world.spawnParticle(Particle.DUST, arc, 2, 0.05, 0.05, 0.05, 0.0, dust);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void explosion(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1);
        world.spawnParticle(Particle.DUST, center, 45, 0.8, 0.6, 0.8, 0.0, dust);
        world.spawnParticle(Particle.FIREWORK, center, 30, 0.5, 0.5, 0.5, 0.2);
    }

    /** Hellish blast: soulfire ring plus a dark red core explosion. */
    private void inferno(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.EXPLOSION, center, 2, 0.2, 0.2, 0.2, 0.0);
        world.spawnParticle(Particle.DUST, center, 40, 0.7, 0.5, 0.7, 0.0, dust);
        for (int i = 0; i < 14; i++) {
            double angle = (Math.PI * 2 / 14) * i;
            Location point = center.clone().add(Math.cos(angle) * 1.0, 0.1, Math.sin(angle) * 1.0);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, point, 2, 0.05, 0.1, 0.05, 0.02);
        }
        world.spawnParticle(Particle.LAVA, center, 8, 0.4, 0.3, 0.4, 0.0);
    }

    private void soul(World world, Location center) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 20 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                double y = tick * 0.08;
                world.spawnParticle(Particle.SOUL, base.clone().add(0, y, 0), 4, 0.25, 0.1, 0.25, 0.01);
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, base.clone().add(0, y, 0), 2, 0.2, 0.05, 0.2, 0.0);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void slash(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.SWEEP_ATTACK, center, 3, 0.3, 0.1, 0.3, 0.0);
        for (int i = -6; i <= 6; i++) {
            double t = i / 6.0;
            Location point = center.clone().add(t * 1.4, Math.sin(t * Math.PI) * 0.4, 0);
            world.spawnParticle(Particle.DUST, point, 2, 0.0, 0.0, 0.0, 0.0, dust);
        }
    }

    /** Frozen shockwave: an expanding ring of snowflakes and icy dust. */
    private void frost(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 10 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                double radius = 0.3 + tick * 0.30;
                int points = 14 + tick * 2;
                for (int i = 0; i < points; i++) {
                    double angle = (Math.PI * 2 / points) * i;
                    Location point = base.clone().add(Math.cos(angle) * radius, 0.1, Math.sin(angle) * radius);
                    world.spawnParticle(Particle.SNOWFLAKE, point, 1, 0.0, 0.05, 0.0, 0.01);
                    if (i % 2 == 0) {
                        world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** A final song: colorful note particles pop around the kill. */
    private void notes(World world, Location center) {
        final Location base = center.clone().add(0, 0.4, 0);
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 12 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                ThreadLocalRandom random = ThreadLocalRandom.current();
                Location point = base.clone().add(
                        random.nextDouble(-0.8, 0.8),
                        random.nextDouble(0.0, 1.0),
                        random.nextDouble(-0.8, 0.8));
                // NOTE picks its rainbow color from the offset-x "speed" argument.
                world.spawnParticle(Particle.NOTE, point, 0, random.nextDouble(), 0, 0, 1.0);
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    // ---- advanced tier (scheduled multi-tick shows) -----------------------

    private void spiral(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone().subtract(0, 1.0, 0);
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 30 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                for (int strand = 0; strand < 2; strand++) {
                    double angle = tick * 0.6 + strand * Math.PI;
                    double y = tick * 0.09;
                    Location point = base.clone().add(Math.cos(angle) * 0.7, y, Math.sin(angle) * 0.7);
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                    world.spawnParticle(Particle.END_ROD, point, 1, 0.0, 0.0, 0.0, 0.0);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Icy comet: a single bright trail rockets skyward and pops. */
    private void comet(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 16 || base.getWorld() == null) {
                    if (base.getWorld() != null) {
                        Location top = base.clone().add(0, 16 * 0.15, 0);
                        world.spawnParticle(Particle.FIREWORK, top, 25, 0.2, 0.2, 0.2, 0.15);
                        world.spawnParticle(Particle.DUST, top, 20, 0.4, 0.4, 0.4, 0.0, dust);
                    }
                    cancel();
                    return;
                }
                Location point = base.clone().add(0, tick * 0.15, 0);
                world.spawnParticle(Particle.DUST, point, 3, 0.08, 0.05, 0.08, 0.0, dust);
                world.spawnParticle(Particle.SNOWFLAKE, point, 2, 0.1, 0.05, 0.1, 0.01);
                world.spawnParticle(Particle.END_ROD, point, 1, 0.0, 0.0, 0.0, 0.0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void vortex(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 24 || base.getWorld() == null) {
                    if (base.getWorld() != null) {
                        world.spawnParticle(Particle.FLASH, base, 1);
                        world.spawnParticle(Particle.DUST, base, 40, 0.2, 0.4, 0.2, 0.0, dust);
                    }
                    cancel();
                    return;
                }
                double radius = 1.6 - tick * 0.06;
                for (int i = 0; i < 6; i++) {
                    double angle = tick * 0.5 + (Math.PI * 2 / 6) * i;
                    Location point = base.clone().add(Math.cos(angle) * radius, 0.2, Math.sin(angle) * radius);
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Dark rift: a swirling portal vortex that swallows the light. */
    private void abyss(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 22 || base.getWorld() == null) {
                    if (base.getWorld() != null) {
                        world.spawnParticle(Particle.REVERSE_PORTAL, base, 40, 0.3, 0.5, 0.3, 0.05);
                        world.spawnParticle(Particle.SQUID_INK, base, 12, 0.2, 0.3, 0.2, 0.03);
                    }
                    cancel();
                    return;
                }
                double radius = 1.5 - tick * 0.05;
                for (int i = 0; i < 5; i++) {
                    double angle = tick * 0.55 + (Math.PI * 2 / 5) * i;
                    Location point = base.clone().add(Math.cos(angle) * radius, 0.25, Math.sin(angle) * radius);
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                    world.spawnParticle(Particle.PORTAL, point, 2, 0.05, 0.05, 0.05, 0.02);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Unstable end rift: a burst of portal energy that blinks shut. */
    private void warp(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.PORTAL, center, 60, 0.4, 0.7, 0.4, 0.4);
        world.spawnParticle(Particle.DUST, center, 25, 0.4, 0.6, 0.4, 0.0, dust);
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick++ >= 8 || base.getWorld() == null) {
                    if (base.getWorld() != null) {
                        world.spawnParticle(Particle.FLASH, base, 1);
                    }
                    cancel();
                    return;
                }
                world.spawnParticle(Particle.REVERSE_PORTAL, base.clone().add(0, tick * 0.1, 0),
                        8, 0.3, 0.2, 0.3, 0.02);
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void nova(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 12 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                double radius = 0.3 + tick * 0.35;
                int points = 16 + tick * 2;
                for (int i = 0; i < points; i++) {
                    double angle = (Math.PI * 2 / points) * i;
                    Location point = base.clone().add(Math.cos(angle) * radius, 0.1, Math.sin(angle) * radius);
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void firework(World world, Location center, Particle.DustOptions dust) {
        // Particle-only firework burst (no entity => no damage/knockback).
        world.spawnParticle(Particle.FIREWORK, center, 60, 0.1, 0.1, 0.1, 0.35);
        world.spawnParticle(Particle.DUST, center, 50, 0.6, 0.6, 0.6, 0.0, dust);
        world.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.0f);
        world.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.0f, 1.0f);
    }

    private void galaxy(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 40 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                double spin = tick * 0.4;
                for (int arm = 0; arm < 3; arm++) {
                    double armOffset = (Math.PI * 2 / 3) * arm;
                    for (int r = 1; r <= 3; r++) {
                        double radius = r * 0.5;
                        double angle = spin + armOffset + r * 0.6;
                        Location point = base.clone().add(
                                Math.cos(angle) * radius,
                                0.2 + Math.sin(spin + r) * 0.15,
                                Math.sin(angle) * radius);
                        world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, dust);
                    }
                }
                world.spawnParticle(Particle.END_ROD, base.clone().add(0, 0.3, 0), 1, 0.1, 0.1, 0.1, 0.0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Shimmering spectrum: a rotating ring that cycles through rainbow hues. */
    private void prism(World world, Location center) {
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 30 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 6; i++) {
                    double angle = tick * 0.45 + (Math.PI * 2 / 6) * i;
                    float hue = ((tick * 12 + i * 60) % 360) / 360.0f;
                    java.awt.Color awt = java.awt.Color.getHSBColor(hue, 0.85f, 1.0f);
                    Particle.DustOptions rainbow = new Particle.DustOptions(
                            Color.fromRGB(awt.getRed(), awt.getGreen(), awt.getBlue()), 1.1f);
                    Location point = base.clone().add(
                            Math.cos(angle) * 1.0,
                            0.2 + Math.sin(tick * 0.3) * 0.4,
                            Math.sin(angle) * 1.0);
                    world.spawnParticle(Particle.DUST, point, 1, 0.0, 0.0, 0.0, 0.0, rainbow);
                }
                world.spawnParticle(Particle.END_ROD, base.clone().add(0, 0.4, 0), 1, 0.05, 0.05, 0.05, 0.0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void totem(World world, Location center) {
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 60, 0.4, 0.6, 0.4, 0.5);
        world.spawnParticle(Particle.END_ROD, center, 20, 0.3, 0.5, 0.3, 0.1);
    }

    /** Blinding pillar of light beaming up from the kill. */
    private void radiant(World world, Location center, Particle.DustOptions dust) {
        final Location base = center.clone().subtract(0, 0.8, 0);
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 16 || base.getWorld() == null) {
                    if (base.getWorld() != null) {
                        world.spawnParticle(Particle.FLASH, base.clone().add(0, 1.0, 0), 1);
                    }
                    cancel();
                    return;
                }
                for (double y = 0; y <= 2.4; y += 0.4) {
                    Location point = base.clone().add(0, y, 0);
                    world.spawnParticle(Particle.DUST, point, 2, 0.15, 0.05, 0.15, 0.0, dust);
                }
                world.spawnParticle(Particle.END_ROD, base.clone().add(0, tick * 0.15, 0), 2, 0.1, 0.05, 0.1, 0.01);
                world.spawnParticle(Particle.WAX_OFF, base.clone().add(0, 1.0, 0), 3, 0.3, 0.6, 0.3, 0.0);
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Scorching cloud of dragon's breath rolling over the kill. */
    private void dragon(World world, Location center, Particle.DustOptions dust) {
        world.spawnParticle(Particle.DRAGON_BREATH, center, 60, 0.7, 0.3, 0.7, 0.02);
        world.spawnParticle(Particle.DUST, center, 25, 0.6, 0.4, 0.6, 0.0, dust);
        final Location base = center.clone();
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= 16 || base.getWorld() == null) {
                    cancel();
                    return;
                }
                double radius = 0.4 + tick * 0.12;
                for (int i = 0; i < 8; i++) {
                    double angle = tick * 0.4 + (Math.PI * 2 / 8) * i;
                    Location point = base.clone().add(Math.cos(angle) * radius, 0.15, Math.sin(angle) * radius);
                    world.spawnParticle(Particle.DRAGON_BREATH, point, 2, 0.05, 0.05, 0.05, 0.01);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
