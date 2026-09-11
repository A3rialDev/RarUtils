package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class PlayerMatchUtil {

    private PlayerMatchUtil() {
    }

    public static Player resolvePlayer(String input) {
        Player exact = Bukkit.getPlayerExact(input);
        if (exact != null) {
            return exact;
        }

        List<Player> matches = matchPlayers(input);
        if (matches.size() == 1) {
            return matches.get(0);
        }
        if (matches.isEmpty()) {
            return null;
        }

        for (Player candidate : matches) {
            if (candidate.getName().equalsIgnoreCase(input)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean hasMultipleMatches(String input) {
        return matchPlayers(input).size() > 1;
    }

    public static List<Player> matchPlayers(String input) {
        List<Player> matches = new ArrayList<>();
        String needle = input.toLowerCase(Locale.ROOT);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                matches.add(online);
            }
        }
        return matches;
    }

    public static List<String> matchNames(String input) {
        List<String> names = new ArrayList<>();
        String needle = input.toLowerCase(Locale.ROOT);
        for (Player online : matchPlayers(input)) {
            names.add(online.getName());
        }
        return names;
    }

    public static List<String> matchNames(String input, RarUtils plugin) {
        return SpoofPlayerUtil.matchNames(plugin, input);
    }

    public static boolean hasMultipleMatches(String input, RarUtils plugin) {
        return SpoofPlayerUtil.hasMultipleMatches(plugin, input);
    }

    public static UUID resolveSpoofUuid(String input, RarUtils plugin) {
        return SpoofPlayerUtil.uuid(plugin, input);
    }

    public static UUID resolveUuid(String input) {
        Player online = resolvePlayer(input);
        return online != null ? online.getUniqueId() : null;
    }
}
