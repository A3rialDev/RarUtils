package net.rarsmp.rarutils.player;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Offsets displayed coordinates for players who enable the random-coords setting
 * (streamer privacy). Does not move the player — only affects placeholders and
 * coordinate text shown to that player.
 */
public final class RandomCoordsService {

    private static final String[] COORD_PLACEHOLDERS = {
            "%player_x%", "%player_y%", "%player_z%",
            "%player_block_x%", "%player_block_y%", "%player_block_z%",
            "%player_x_int%", "%player_y_int%", "%player_z_int%",
            "%player_x_fixed%", "%player_y_fixed%", "%player_z_fixed%"
    };

    private final RarUtils plugin;
    private final Map<UUID, CoordOffset> offsets = new ConcurrentHashMap<>();

    public RandomCoordsService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void clear(UUID uuid) {
        offsets.remove(uuid);
    }

    public boolean isSpoofing(Player player) {
        if (player == null || plugin.getPlayerSettingsService() == null) {
            return false;
        }
        return plugin.getPlayerSettingsService().getBooleanOrDefault(player, "random-coords", false);
    }

    public void refreshOffset(Player player) {
        if (player == null) {
            return;
        }
        offsets.put(player.getUniqueId(), CoordOffset.random(plugin));
    }

    public int displayBlockX(Player player) {
        Location location = player.getLocation();
        return location.getBlockX() + offset(player).x();
    }

    public int displayBlockY(Player player) {
        Location location = player.getLocation();
        return location.getBlockY() + offset(player).y();
    }

    public int displayBlockZ(Player player) {
        Location location = player.getLocation();
        return location.getBlockZ() + offset(player).z();
    }

    public String displayCoords(Player player) {
        return displayBlockX(player) + ", " + displayBlockY(player) + ", " + displayBlockZ(player);
    }

    public String applyPlaceholderSpoof(Player player, String text) {
        if (text == null || text.isEmpty() || player == null || !isSpoofing(player)) {
            return text;
        }
        String result = text;
        int x = displayBlockX(player);
        int y = displayBlockY(player);
        int z = displayBlockZ(player);
        for (String token : COORD_PLACEHOLDERS) {
            if (!result.contains(token)) {
                continue;
            }
            result = switch (token) {
                case "%player_x%", "%player_block_x%", "%player_x_int%", "%player_x_fixed%" ->
                        result.replace(token, formatCoord(x));
                case "%player_y%", "%player_block_y%", "%player_y_int%", "%player_y_fixed%" ->
                        result.replace(token, formatCoord(y));
                case "%player_z%", "%player_block_z%", "%player_z_int%", "%player_z_fixed%" ->
                        result.replace(token, formatCoord(z));
                default -> result;
            };
        }
        return result;
    }

    private CoordOffset offset(Player player) {
        return offsets.computeIfAbsent(player.getUniqueId(), ignored -> CoordOffset.random(plugin));
    }

    private static String formatCoord(int value) {
        return String.format(Locale.US, "%.2f", (double) value);
    }

    private record CoordOffset(int x, int y, int z) {
        static CoordOffset random(RarUtils plugin) {
            int range = Math.max(64, plugin.getSettingsConfig().getInt("gui.random-coords.offset-range", 2048));
            ThreadLocalRandom random = ThreadLocalRandom.current();
            return new CoordOffset(
                    random.nextInt(-range, range + 1),
                    random.nextInt(-range / 4, range / 4 + 1),
                    random.nextInt(-range, range + 1));
        }
    }
}
