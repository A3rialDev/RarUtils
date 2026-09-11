package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class GamemodeSpeedService {

    private final RarUtils plugin;

    public GamemodeSpeedService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean looksLikeMultiplier(String input) {
        return parseMultiplier(input) != null;
    }

    public Float parseMultiplier(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String value = input.trim().toLowerCase(Locale.ROOT);
        if (value.endsWith("x")) {
            value = value.substring(0, value.length() - 1).trim();
        }
        if (value.isEmpty()) {
            return null;
        }
        try {
            float multiplier = Float.parseFloat(value);
            if (multiplier <= 0.0f) {
                return null;
            }
            float max = (float) speedSection().getDouble("max-multiplier", 10.0);
            return Math.min(multiplier, max);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public void apply(Player player, GameMode mode, Float multiplier) {
        ConfigurationSection speed = speedSection();
        float defaultFly = (float) speed.getDouble("default-fly", 0.1);
        float defaultWalk = (float) speed.getDouble("default-walk", 0.2);

        if (multiplier == null) {
            player.setFlySpeed(clamp(defaultFly));
            player.setWalkSpeed(clamp(defaultWalk));
            return;
        }

        float fly = clamp(defaultFly * multiplier);
        float walk = clamp(defaultWalk * multiplier);
        switch (mode) {
            case CREATIVE, SPECTATOR -> {
                player.setFlySpeed(fly);
                player.setWalkSpeed(walk);
            }
            case SURVIVAL, ADVENTURE -> {
                player.setFlySpeed(clamp(defaultFly));
                player.setWalkSpeed(walk);
            }
            default -> {
                player.setFlySpeed(clamp(defaultFly));
                player.setWalkSpeed(clamp(defaultWalk));
            }
        }
    }

    public String formatMultiplier(float multiplier) {
        if (Math.rint(multiplier) == multiplier) {
            return ((int) multiplier) + "x";
        }
        return String.format(Locale.ROOT, "%.1fx", multiplier);
    }

    private ConfigurationSection speedSection() {
        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection gamemode = config.getConfigurationSection("gamemode");
        if (gamemode == null) {
            return config;
        }
        ConfigurationSection speed = gamemode.getConfigurationSection("speed");
        return speed != null ? speed : gamemode;
    }

    private static float clamp(float speed) {
        return Math.max(0.01f, Math.min(1.0f, speed));
    }
}
