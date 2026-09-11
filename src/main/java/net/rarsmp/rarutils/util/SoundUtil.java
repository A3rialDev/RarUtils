package net.rarsmp.rarutils.util;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class SoundUtil {

    private SoundUtil() {
    }

    public static void play(Player player, ConfigurationSection config, String soundKey) {
        play(player, config, soundKey, false);
    }

    public static void playFollowing(Player player, ConfigurationSection config, String soundKey) {
        play(player, config, soundKey, true);
    }

    /** Angry villager for failed actions (queue errors, invalid clicks, etc.). */
    public static void playError(Player player, ConfigurationSection config) {
        play(player, config, "queue-fail", false);
    }

    private static void play(Player player, ConfigurationSection config, String soundKey, boolean follow) {
        if (config == null) {
            playFallback(player);
            return;
        }
        ConfigurationSection sounds = config.getConfigurationSection("sounds");
        if (sounds != null) {
            ConfigurationSection entry = sounds.getConfigurationSection(soundKey);
            String soundName = entry != null
                    ? entry.getString("sound", sounds.getString(soundKey, "ENTITY_EXPERIENCE_ORB_PICKUP"))
                    : sounds.getString(soundKey, "ENTITY_EXPERIENCE_ORB_PICKUP");
            float volume = entry != null
                    ? (float) entry.getDouble("volume", sounds.getDouble("volume", 1.0))
                    : (float) sounds.getDouble("volume", 1.0);
            float pitch = entry != null
                    ? (float) entry.getDouble("pitch", sounds.getDouble("pitch", 1.0))
                    : (float) sounds.getDouble("pitch", 1.0);
            playNamed(player, soundName, volume, pitch, follow);
            return;
        }

        if (config.contains(soundKey)) {
            playNamed(
                    player,
                    config.getString(soundKey, "ENTITY_EXPERIENCE_ORB_PICKUP"),
                    (float) config.getDouble("volume", 1.0),
                    (float) config.getDouble("pitch", 1.0),
                    follow
            );
            return;
        }

        playFallback(player);
    }

    public static void playCountdownTick(Player player, ConfigurationSection config) {
        play(player, config, "countdown-tick", false);
    }

    private static void playNamed(Player player, String soundName, float volume, float pitch, boolean follow) {
        if ("UI_BUTTON_CLICK".equalsIgnoreCase(soundName)) {
            pitch = 1.0f;
        }
        try {
            org.bukkit.Sound sound = org.bukkit.Sound.valueOf(soundName.toUpperCase(Locale.ROOT));
            if (follow) {
                player.playSound(player, sound, volume, pitch);
            } else {
                player.playSound(player.getLocation(), sound, volume, pitch);
            }
        } catch (IllegalArgumentException ignored) {
            playFallback(player);
        }
    }

    private static void playNamed(Player player, String soundName, float volume, float pitch) {
        playNamed(player, soundName, volume, pitch, false);
    }

    private static Key toAdventureKey(String bukkitSoundName) {
        String path = bukkitSoundName.toLowerCase(Locale.ROOT);
        if (path.startsWith("music_disc_")) {
            path = "music_disc." + path.substring("music_disc_".length());
        }
        return Key.key("minecraft", path);
    }

    public static void stop(Player player, ConfigurationSection config, String soundKey) {
        if (player == null || config == null) {
            return;
        }
        ConfigurationSection sounds = config.getConfigurationSection("sounds");
        if (sounds == null) {
            return;
        }
        ConfigurationSection entry = sounds.getConfigurationSection(soundKey);
        String soundName = entry != null
                ? entry.getString("sound", sounds.getString(soundKey, ""))
                : sounds.getString(soundKey, "");
        if (soundName == null || soundName.isBlank()) {
            return;
        }
        try {
            org.bukkit.Sound sound = org.bukkit.Sound.valueOf(soundName.toUpperCase(Locale.ROOT));
            player.stopSound(sound);
            Audience audience = player;
            audience.stopSound(SoundStop.named(toAdventureKey(soundName)));
            audience.stopSound(SoundStop.source(Sound.Source.RECORD));
        } catch (IllegalArgumentException ignored) {
        }
    }

    private static void playFallback(Player player) {
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
    }
}
