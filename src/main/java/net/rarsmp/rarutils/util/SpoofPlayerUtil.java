package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.spoof.SpoofPlayerService;
import net.rarsmp.rarutils.spoof.SpoofPlayerService.SpoofPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Resolves spoofed tablist players for player-facing commands (msg, tpa, teams, etc.). */
public final class SpoofPlayerUtil {

    private SpoofPlayerUtil() {
    }

    public static SpoofPlayer find(RarUtils plugin, String name) {
        if (plugin == null || plugin.getSpoofPlayerService() == null || name == null || name.isBlank()) {
            return null;
        }
        return plugin.getSpoofPlayerService().findByName(name);
    }

    public static SpoofPlayer findByUuid(RarUtils plugin, UUID uuid) {
        if (plugin == null || plugin.getSpoofPlayerService() == null || uuid == null) {
            return null;
        }
        return plugin.getSpoofPlayerService().findByUuid(uuid);
    }

    public static String name(RarUtils plugin, UUID uuid) {
        SpoofPlayer bot = findByUuid(plugin, uuid);
        return bot != null ? bot.name() : null;
    }

    public static UUID uuid(RarUtils plugin, String name) {
        SpoofPlayer bot = find(plugin, name);
        return bot != null ? bot.uuid() : null;
    }

    public static List<String> matchNames(RarUtils plugin, String prefix) {
        List<String> names = new ArrayList<>(PlayerMatchUtil.matchNames(prefix));
        SpoofPlayerService service = plugin != null ? plugin.getSpoofPlayerService() : null;
        if (service == null) {
            return names;
        }
        String needle = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        for (SpoofPlayer bot : service.list()) {
            if (bot.name().toLowerCase(Locale.ROOT).startsWith(needle) && !names.contains(bot.name())) {
                names.add(bot.name());
            }
        }
        return names;
    }

    public static boolean hasMultipleMatches(RarUtils plugin, String input) {
        return matchNames(plugin, input).size() > 1;
    }
}
