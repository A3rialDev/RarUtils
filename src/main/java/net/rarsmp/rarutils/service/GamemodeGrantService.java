package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class GamemodeGrantService {

    private final RarUtils plugin;

    public GamemodeGrantService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void apply(Player target, GameMode mode) {
        target.setGameMode(mode);
        syncFlightState(target, mode);
        if (plugin.getFlyService() != null) {
            plugin.getFlyService().onGamemodeChange(target);
        }
        if (!LuckPermsHook.isAvailable()) {
            return;
        }

        revokePermissions(target, allConfiguredPermissions());
        List<String> grants = permissionsFor(mode);
        LuckPermsHook.grantPermissions(target.getUniqueId(), grants);
    }

    private static void syncFlightState(Player target, GameMode mode) {
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return;
        }
        target.setFlying(false);
        target.setAllowFlight(false);
    }

    private List<String> permissionsFor(GameMode mode) {
        ConfigurationSection section = permissionsSection();
        if (section == null) {
            return List.of();
        }
        String key = switch (mode) {
            case CREATIVE -> "creative";
            case SPECTATOR -> "spectator";
            default -> "survival";
        };
        return section.getStringList(key);
    }

    private Set<String> allConfiguredPermissions() {
        ConfigurationSection section = permissionsSection();
        Set<String> permissions = new LinkedHashSet<>();
        if (section == null) {
            return permissions;
        }
        for (String key : List.of("creative", "spectator", "survival")) {
            permissions.addAll(section.getStringList(key));
        }
        return permissions;
    }

    private void revokePermissions(Player target, Set<String> permissions) {
        LuckPermsHook.revokePermissions(target.getUniqueId(), new ArrayList<>(permissions));
    }

    private ConfigurationSection permissionsSection() {
        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection gamemode = config.getConfigurationSection("gamemode");
        return gamemode != null ? gamemode.getConfigurationSection("permissions") : null;
    }
}
