package net.rarsmp.rarutils.tab;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.language.LanguageService;
import net.rarsmp.rarutils.nametag.hook.PapiHook;
import net.rarsmp.rarutils.service.LuckPermsHook;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Text pipeline for the built-in tab: resolves built-in placeholders
 * (%ping%, %online%, %bungee_total%, %network_online%, %season%, %animation:x%), then PlaceholderAPI,
 * converts legacy color codes to MiniMessage and deserializes, so legacy
 * (&7, &#FF9500) and MiniMessage (<shadow:...>) can be mixed like TAB does.
 */
final class TabText {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final String[] LEGACY_COLOR_TAGS = new String[128];
    private static final String[] LEGACY_FORMAT_TAGS = new String[128];

    static {
        LEGACY_COLOR_TAGS['0'] = "<black>";
        LEGACY_COLOR_TAGS['1'] = "<dark_blue>";
        LEGACY_COLOR_TAGS['2'] = "<dark_green>";
        LEGACY_COLOR_TAGS['3'] = "<dark_aqua>";
        LEGACY_COLOR_TAGS['4'] = "<dark_red>";
        LEGACY_COLOR_TAGS['5'] = "<dark_purple>";
        LEGACY_COLOR_TAGS['6'] = "<gold>";
        LEGACY_COLOR_TAGS['7'] = "<gray>";
        LEGACY_COLOR_TAGS['8'] = "<dark_gray>";
        LEGACY_COLOR_TAGS['9'] = "<blue>";
        LEGACY_COLOR_TAGS['a'] = "<green>";
        LEGACY_COLOR_TAGS['b'] = "<aqua>";
        LEGACY_COLOR_TAGS['c'] = "<red>";
        LEGACY_COLOR_TAGS['d'] = "<light_purple>";
        LEGACY_COLOR_TAGS['e'] = "<yellow>";
        LEGACY_COLOR_TAGS['f'] = "<white>";
        LEGACY_FORMAT_TAGS['k'] = "<obf>";
        LEGACY_FORMAT_TAGS['l'] = "<b>";
        LEGACY_FORMAT_TAGS['m'] = "<st>";
        LEGACY_FORMAT_TAGS['n'] = "<u>";
        LEGACY_FORMAT_TAGS['o'] = "<i>";
        LEGACY_FORMAT_TAGS['r'] = "<reset>";
    }

    private final RarUtils plugin;
    private final Map<String, TabAnimation> animations = new HashMap<>();
    private Supplier<Integer> networkOnline = () -> Bukkit.getOnlinePlayers().size();
    private int season = 2;

    TabText(RarUtils plugin) {
        this.plugin = plugin;
    }

    void setAnimations(Map<String, TabAnimation> loaded) {
        animations.clear();
        animations.putAll(loaded);
    }

    void setNetworkOnlineSupplier(Supplier<Integer> supplier) {
        this.networkOnline = supplier;
    }

    void setSeason(int season) {
        this.season = Math.max(1, season);
    }

    Component render(Player player, String raw) {
        return renderMini(player, raw);
    }

    /** Header/footer tablist text — no drop shadow (scoreboard keeps shadow via {@link #render}). */
    Component renderTab(Player player, String raw) {
        return parseMini(stripShadow(resolve(player, raw)));
    }

    /** Scoreboard and tablist names cannot render MiniMessage tags — use legacy parsing. */
    Component renderLegacy(Player player, String raw) {
        return parseLegacy(resolve(player, raw));
    }

    /** Full MiniMessage pipeline for header, footer, and scoreboard (supports shadow tags). */
    Component renderMini(Player player, String raw) {
        return parseMini(resolve(player, raw));
    }

    static Component parseMini(String text) {
        try {
            return MINI.deserialize(legacyToMini(text));
        } catch (Exception ex) {
            return parseLegacy(text);
        }
    }

    static Component parseLegacy(String text) {
        // resolve() already translated for the tab viewer — do not re-localize via context.
        return TextUtil.parse(prepareLegacyText(text), null);
    }

    static String stripShadow(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String text = input.replaceAll("(?i)<shadow:[^>]+>", "");
        return text.replaceAll("(?i)</shadow>", "");
    }

    static String prepareLegacyText(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String text = stripShadow(input);
        text = text.replaceAll("<#([0-9a-fA-F]{6})>", "&#$1");
        text = text.replaceAll("(?i)<[a-z_]+(:[^>]*)?>", "");
        text = text.replaceAll("(?i)</[a-z_]+>", "");
        text = text.replaceAll("%[A-Za-z0-9_:,\\-\\. ]+%", "");
        return text;
    }

    /** @deprecated use {@link #parseMini(String)} or {@link #parseLegacy(String)} */
    static Component parse(String text) {
        return parseLegacy(text);
    }

    /** Resolves built-in + animation + PAPI placeholders, leaves formatting codes. */
    String resolve(Player player, String raw) {
        String text = raw;
        if (player != null) {
            LanguageService languageService = plugin.getLanguageService();
            if (languageService != null) {
                text = languageService.translateTemplate(player, text);
            }
        }
        if (text.contains("%animation:")) {
            Map<String, Integer> groupFrame = new HashMap<>();
            for (Map.Entry<String, TabAnimation> entry : animations.entrySet()) {
                String token = "%animation:" + entry.getKey() + "%";
                if (!text.contains(token)) {
                    continue;
                }
                TabAnimation animation = entry.getValue();
                int frameIndex;
                if (animation.group() == null) {
                    frameIndex = animation.frameIndex();
                } else {
                    frameIndex = groupFrame.computeIfAbsent(animation.group(), key -> animation.frameIndex());
                }
                text = text.replace(token, animation.frameAt(frameIndex));
            }
        }
        if (player != null) {
            text = text.replace("%ping%", String.valueOf(player.getPing()))
                    .replace("%player%", player.getName())
                    .replace("%player_name%", player.getName());
            // Resolve LuckPerms meta directly so it works without the PAPI
            // luckperms expansion; raw placeholders never reach the tablist.
            if (text.contains("%luckperms_prefix%")) {
                text = text.replace("%luckperms_prefix%", LuckPermsHook.getPrefix(player));
            }
            if (text.contains("%luckperms_suffix%")) {
                text = text.replace("%luckperms_suffix%", LuckPermsHook.getSuffix(player));
            }
        }
        text = text.replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%bungee_total%", String.valueOf(networkOnline.get()))
                .replace("%network_online%", String.valueOf(networkOnline.get()))
                .replace("%peak_online%", String.valueOf(plugin.getPeakPlayerService() != null
                        ? plugin.getPeakPlayerService().peakOnline() : Bukkit.getOnlinePlayers().size()))
                .replace("%season%", String.valueOf(season));
        if (player != null) {
            text = text.replace("%player_head%", "<head:" + player.getName() + ">");
            text = resolveTeamPlaceholders(player, text);
        }
        text = resolveTinyCaps(text);
        if (player != null) {
            text = PapiHook.setPlaceholders(player, text);
        }
        text = text.replaceAll("%[A-Za-z0-9_:,\\-\\. ]+%", "");
        if (player != null) {
            LanguageService languageService = plugin.getLanguageService();
            if (languageService != null) {
                text = languageService.translateFormatted(player, text);
            }
        }
        return text;
    }

    private String resolveTeamPlaceholders(Player player, String text) {
        if (!text.contains("%rarutils_team")) {
            return text;
        }
        net.rarsmp.rarutils.team.TeamService teamService = plugin.getTeamService();
        if (teamService == null) {
            return text.replace("%rarutils_team_name%", "No Team")
                    .replace("%rarutils_team_leader%", "—")
                    .replace("%rarutils_team_home%", "Not set")
                    .replace("%rarutils_team_scoreboard%", "&#FF9500No Team");
        }
        return teamService.getTeamByMember(player.getUniqueId())
                .map(team -> text
                        .replace("%rarutils_team_name%", team.displayName())
                        .replace("%rarutils_team_tab%", "&#FF9500" + team.displayName())
                        .replace("%rarutils_team_leader%", teamService.resolveName(team.ownerUuid()))
                        .replace("%rarutils_team_home%", team.hasHome() ? "Set" : "Not set")
                        .replace("%rarutils_team_scoreboard%", "&#FF9500" + team.displayName()))
                .orElse(text.replace("%rarutils_team_name%", "No Team")
                        .replace("%rarutils_team_tab%", "&7No Team")
                        .replace("%rarutils_team_leader%", "—")
                        .replace("%rarutils_team_home%", "Not set")
                        .replace("%rarutils_team_scoreboard%", "&#FF9500No Team"));
    }

    /** {@code %tinycaps:rarsmp.com%} → LingoJam-style small caps for tab/scoreboard text. */
    private static String resolveTinyCaps(String text) {
        String marker = "%tinycaps:";
        if (!text.contains(marker)) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        int cursor = 0;
        while (cursor < text.length()) {
            int start = text.indexOf(marker, cursor);
            if (start < 0) {
                out.append(text, cursor, text.length());
                break;
            }
            out.append(text, cursor, start);
            int contentStart = start + marker.length();
            int end = text.indexOf('%', contentStart);
            if (end < 0) {
                out.append(text, start, text.length());
                break;
            }
            out.append(TextUtil.toTinyCaps(text.substring(contentStart, end)));
            cursor = end + 1;
        }
        return out.toString();
    }

    static String legacyToMini(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length() + 16);
        boolean styled = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if ((c == '&' || c == '§') && i + 1 < input.length()) {
                char code = Character.toLowerCase(input.charAt(i + 1));
                if (code == '#' && i + 7 < input.length() && isHex(input, i + 2, 6)) {
                    if (styled) {
                        out.append("<reset>");
                    }
                    out.append("<color:#").append(input, i + 2, i + 8).append('>');
                    styled = false;
                    i += 7;
                    continue;
                }
                if (code < 128 && LEGACY_COLOR_TAGS[code] != null) {
                    if (styled) {
                        out.append("<reset>");
                    }
                    out.append(LEGACY_COLOR_TAGS[code]);
                    styled = false;
                    i++;
                    continue;
                }
                if (code == 'r') {
                    out.append("<reset>");
                    styled = false;
                    i++;
                    continue;
                }
                if (code < 128 && LEGACY_FORMAT_TAGS[code] != null) {
                    out.append(LEGACY_FORMAT_TAGS[code]);
                    styled = true;
                    i++;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    private static boolean isHex(String text, int from, int length) {
        for (int i = from; i < from + length; i++) {
            char c = text.charAt(i);
            if (Character.digit(c, 16) < 0) {
                return false;
            }
        }
        return true;
    }

    static final class TabAnimation {
        private final long intervalMillis;
        private final java.util.List<String> frames;
        private final String group;

        TabAnimation(long intervalMillis, java.util.List<String> frames, String group) {
            this.intervalMillis = Math.max(50L, intervalMillis);
            this.frames = frames.isEmpty() ? java.util.List.of("") : frames;
            this.group = group == null || group.isBlank() ? null : group;
        }

        String group() {
            return group;
        }

        int frameIndex() {
            return (int) ((System.currentTimeMillis() / intervalMillis) % frames.size());
        }

        String frameAt(int index) {
            if (frames.isEmpty()) {
                return "";
            }
            int safe = Math.floorMod(index, frames.size());
            return frames.get(safe);
        }
    }
}
