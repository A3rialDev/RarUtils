package net.rarsmp.rarutils.nametag.hook;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.nametag.NameTagService;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.regex.Pattern;

public class PapiHook {
    private static final @NotNull Pattern PLACEHOLDER_REGEX = Pattern.compile("%(?!rel_)[^%]+%");
    private static final @NotNull Pattern RELATIVE_PLACEHOLDER_REGEX = Pattern.compile("%[^%]+%");

    public static boolean isPapi() {
        return Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
    }

    /**
     * Placeholders that must work even without PlaceholderAPI installed —
     * otherwise nametags/tab render the raw %player_name% text.
     */
    private static String applyBuiltins(Player one, String text) {
        if (one == null || text == null || text.indexOf('%') == -1) {
            return text;
        }
        return text.replace("%player_name%", one.getName())
                .replace("%player_displayname%", one.getName())
                .replace("%player%", one.getName());
    }

    private static Component applyBuiltins(Player one, Component text) {
        if (one == null) {
            return text;
        }
        return text.replaceText(TextReplacementConfig.builder()
                .matchLiteral("%player_name%")
                .replacement(one.getName())
                .build());
    }

    public static String setPlaceholders(Player one, String text) {
        String formatted = applyBuiltins(one, text);
        // spoof must replace the raw %player_x% tokens BEFORE PlaceholderAPI
        // resolves them into real coordinates — afterwards there is nothing
        // left to spoof and random-coords silently does nothing
        formatted = applyCoordSpoof(one, formatted);
        if (isPapi()) {
            formatted = PlaceholderAPI.setPlaceholders(one, formatted);
        }
        return formatted;
    }

    private static volatile boolean coordSpoofDisabled = false;

    private static String applyCoordSpoof(Player one, String formatted) {
        if (coordSpoofDisabled || one == null || formatted == null || formatted.indexOf('%') == -1) {
            return formatted;
        }
        try {
            RarUtils plugin = resolvePlugin();
            if (plugin == null || plugin.getRandomCoordsService() == null) {
                return formatted;
            }
            return plugin.getRandomCoordsService().applyPlaceholderSpoof(one, formatted);
        } catch (Throwable t) {
            // Never let a coord-spoof failure spam the sidebar/nametag tick loop: disable
            // the feature after the first failure and log it exactly once.
            coordSpoofDisabled = true;
            Bukkit.getLogger().warning("[RarUtils] Coordinate spoof disabled after error: " + t);
            return formatted;
        }
    }

    /**
     * Resolves the RarUtils instance WITHOUT referencing NameTagService — that class imports
     * packetevents, and touching it from this per-tick path would force packetevents linking
     * (and a NoClassDefFoundError spam) on servers where packetevents isn't on this classpath.
     */
    private static RarUtils resolvePlugin() {
        var plugin = Bukkit.getPluginManager().getPlugin("RarUtils");
        return plugin instanceof RarUtils rarUtils ? rarUtils : null;
    }

    public static Component setPlaceholders(Player one, Component text) {
        text = applyBuiltins(one, text);
        if (!isPapi()) return text;

        return text.replaceText(TextReplacementConfig.builder()
            .match(PLACEHOLDER_REGEX)
            .replacement((match, ctx) -> {
                String matchedText = applyCoordSpoof(one, match.group());
                String parsed = PlaceholderAPI.setPlaceholders(one, matchedText);
                return Component.text(parsed);
            })
            .build()
        );
    }

    public static Component setRelationalPlaceholders(Player one, Player two, Component text) {
        text = applyBuiltins(two != null ? two : one, text);
        if (!isPapi()) return text;

        return text.replaceText(TextReplacementConfig.builder()
            .match(RELATIVE_PLACEHOLDER_REGEX)
            .replacement((match, ctx) -> {
                String matchedText = match.group();
                String parsed = PlaceholderAPI.setRelationalPlaceholders(one, two, matchedText);
                return NameTagService.getInstance().getFormatter().format(parsed);
            })
            .build()
        );
    }

}
