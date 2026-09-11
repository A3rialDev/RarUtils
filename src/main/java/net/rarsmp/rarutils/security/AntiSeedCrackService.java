package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.map.MapCursor;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class AntiSeedCrackService {

    private final RarUtils plugin;
    private Set<String> blockedCommands = Set.of();
    private Set<String> blockedPrefixes = Set.of();

    public AntiSeedCrackService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration config = plugin.getSecurityConfig();
        blockedCommands = new HashSet<>();
        blockedPrefixes = new HashSet<>();
        if (!enabled()) {
            return;
        }
        for (String entry : config.getStringList("anti-seedcrack.blocked-commands")) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            String normalized = entry.trim().toLowerCase(Locale.ROOT);
            if (normalized.endsWith(":")) {
                blockedPrefixes.add(normalized.substring(0, normalized.length() - 1));
            } else if (normalized.endsWith("*")) {
                blockedPrefixes.add(normalized.substring(0, normalized.length() - 1));
            } else {
                blockedCommands.add(normalized);
            }
        }
    }

    public boolean enabled() {
        return plugin.getSecurityConfig().getBoolean("anti-seedcrack.enabled", true);
    }

    public boolean stripMapStructureMarkers() {
        return enabled()
                && plugin.getSecurityConfig().getBoolean("anti-seedcrack.strip-map-structure-markers", true);
    }

    public boolean blockBuriedTreasureMaps() {
        return enabled()
                && plugin.getSecurityConfig().getBoolean("anti-seedcrack.block-buried-treasure-maps", false);
    }

    public boolean isBlockedCommand(String baseCommand) {
        if (!enabled() || baseCommand == null || baseCommand.isBlank()) {
            return false;
        }
        String normalized = baseCommand.toLowerCase(Locale.ROOT);
        if (blockedCommands.contains(normalized)) {
            return true;
        }
        for (String prefix : blockedPrefixes) {
            if (normalized.equals(prefix) || normalized.startsWith(prefix + ":")) {
                return true;
            }
        }
        return false;
    }

    public boolean isStructureMapMarker(MapCursor.Type type) {
        if (type == null) {
            return false;
        }
        if (type == MapCursor.Type.PLAYER
                || type == MapCursor.Type.PLAYER_OFF_MAP
                || type == MapCursor.Type.PLAYER_OFF_LIMITS
                || type == MapCursor.Type.FRAME) {
            return false;
        }
        if (type.name().startsWith("BANNER_")) {
            return false;
        }
        if (type == MapCursor.Type.RED_X
                || type == MapCursor.Type.TARGET_X
                || type == MapCursor.Type.TARGET_POINT) {
            return blockBuriedTreasureMaps();
        }
        return type == MapCursor.Type.MANSION
                || type == MapCursor.Type.MONUMENT
                || type == MapCursor.Type.JUNGLE_TEMPLE
                || type == MapCursor.Type.SWAMP_HUT
                || type == MapCursor.Type.TRIAL_CHAMBERS
                || type == MapCursor.Type.VILLAGE_DESERT
                || type == MapCursor.Type.VILLAGE_PLAINS
                || type == MapCursor.Type.VILLAGE_SAVANNA
                || type == MapCursor.Type.VILLAGE_SNOWY
                || type == MapCursor.Type.VILLAGE_TAIGA
                || type == MapCursor.Type.BLUE_MARKER;
    }
}
