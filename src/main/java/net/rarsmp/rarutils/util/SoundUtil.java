package net.rarsmp.rarutils.util;

import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

public final class SoundUtil {

    private SoundUtil() {
    }

    public static void play(Player player, ConfigurationSection config, String soundKey) {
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
                    ? (float) entry.getDouble("pitch", sounds.getDouble("pitch", 1.2))
                    : (float) sounds.getDouble("pitch", 1.2);
            playNamed(player, soundName, volume, pitch);
            return;
        }

        if (config.contains(soundKey)) {
            playNamed(
                    player,
                    config.getString(soundKey, "ENTITY_EXPERIENCE_ORB_PICKUP"),
                    (float) config.getDouble("volume", 1.0),
                    (float) config.getDouble("pitch", 1.2)
            );
            return;
        }

        playFallback(player);
    }

    public static void playCountdownTick(Player player, ConfigurationSection config) {
        play(player, config, "countdown-tick");
    }

    private static void playNamed(Player player, String soundName, float volume, float pitch) {
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase());
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (IllegalArgumentException ignored) {
            playFallback(player);
        }
    }

    private static void playFallback(Player player) {
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
    }
}
