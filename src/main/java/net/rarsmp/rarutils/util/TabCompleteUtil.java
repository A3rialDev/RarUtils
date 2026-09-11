package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.guard.GuardRegion;
import net.rarsmp.rarutils.guard.GuardService;
import net.rarsmp.rarutils.guard.GuardZoneType;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class TabCompleteUtil {

    private TabCompleteUtil() {
    }

    /** Paper {@code BasicCommand#suggest} often passes an empty array when the cursor is right after the label. */
    public static String[] normalizeSuggestArgs(String[] args) {
        if (args == null || args.length == 0) {
            return new String[]{""};
        }
        return args;
    }

    public static String arg(String[] args, int index) {
        if (args == null || index < 0 || index >= args.length || args[index] == null) {
            return "";
        }
        return args[index];
    }

    public static List<String> filter(String partial, String... options) {
        String prefix = partial == null ? "" : partial.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option != null && option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }

    public static List<String> filter(String partial, Collection<String> options) {
        String prefix = partial == null ? "" : partial.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String option : options) {
            if (option != null && option.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                matches.add(option);
            }
        }
        return matches;
    }

    public static List<String> merge(List<String> first, List<String> second) {
        Set<String> merged = new LinkedHashSet<>();
        if (first != null) {
            merged.addAll(first);
        }
        if (second != null) {
            merged.addAll(second);
        }
        return new ArrayList<>(merged);
    }

    public static List<String> none() {
        return List.of();
    }

    public static List<String> onlinePlayers(String partial, RarUtils plugin) {
        return SpoofPlayerUtil.matchNames(plugin, partial);
    }

    public static List<String> onlinePlayers(String partial) {
        return PlayerMatchUtil.matchNames(partial);
    }

    public static List<String> guardZoneTypes(String partial) {
        return filter(partial, "spawn", "afk", "rtp", "custom");
    }

    public static List<String> guardNotifyToggles(String partial) {
        return filter(partial, "notify-on", "notify-off", "on", "off");
    }

    public static List<String> guardRegionIds(GuardService guard, String partial) {
        if (guard == null) {
            return none();
        }
        List<String> ids = new ArrayList<>();
        for (GuardRegion region : guard.allRegions()) {
            ids.add(region.id());
        }
        return filter(partial, ids);
    }

    public static List<String> guardSpawnRegionIds(GuardService guard, String partial) {
        if (guard == null) {
            return none();
        }
        List<String> ids = new ArrayList<>();
        for (GuardRegion region : guard.allRegions()) {
            if (region.type() == GuardZoneType.GUARD) {
                ids.add(region.id());
            }
        }
        return filter(partial, ids);
    }

    public static List<String> guardBypassScopes(GuardService guard, UUID targetUuid, String partial) {
        if (guard == null) {
            return none();
        }
        Set<String> scopes = new LinkedHashSet<>();
        scopes.addAll(guard.bypassRegionNames(targetUuid));
        for (GuardRegion region : guard.allRegions()) {
            if (region.type() == GuardZoneType.GUARD) {
                scopes.add(region.id());
            }
        }
        Bukkit.getWorlds().forEach(world -> scopes.add(world.getName()));
        return filter(partial, scopes);
    }

    public static List<String> worldNames(String partial) {
        List<String> names = new ArrayList<>();
        Bukkit.getWorlds().forEach(world -> names.add(world.getName()));
        return filter(partial, names);
    }

    public static boolean isExactSubcommand(String token, String... options) {
        if (token == null || token.isBlank()) {
            return false;
        }
        String lower = token.toLowerCase(Locale.ROOT);
        for (String option : options) {
            if (option != null && option.equalsIgnoreCase(lower)) {
                return true;
            }
        }
        return false;
    }
}
