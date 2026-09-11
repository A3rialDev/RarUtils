package net.rarsmp.rarutils.nametag.config;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.nametag.hook.PapiHook;
import net.rarsmp.rarutils.service.LuckPermsHook;
import net.rarsmp.rarutils.stats.PlayerStats;
import net.rarsmp.rarutils.stats.PlayerStatsService;
import net.rarsmp.rarutils.team.Team;
import net.rarsmp.rarutils.team.TeamService;
import net.rarsmp.rarutils.util.NameScrambleUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class NametagPlaceholderResolver {

    private NametagPlaceholderResolver() {
    }

    public static boolean isNameHidden(@NotNull RarUtils plugin, @NotNull Player player) {
        return plugin.getPlayerSettingsService() != null
                && plugin.getPlayerSettingsService().isNameScramblingEnabled(player);
    }

    /** Single-line obfuscated nametag shown while name visibility is hidden. */
    public static @NotNull String resolveHiddenLine(
            @NotNull RarUtils plugin,
            @Nullable ConfigurationSection defaults,
            @NotNull ConfigurationSection section,
            @NotNull Player player
    ) {
        String prefix = nullToEmpty(LuckPermsHook.getPrefix(player));
        String nameColor = resolveNameColor(player, prefix, defaults, section);
        return nameColor + NameScrambleUtil.obfuscate(player.getName());
    }

    public static @NotNull String resolve(
            @NotNull RarUtils plugin,
            @Nullable ConfigurationSection defaults,
            @NotNull ConfigurationSection section,
            @NotNull Player player,
            @NotNull String line
    ) {
        String prefix = nullToEmpty(LuckPermsHook.getPrefix(player));
        String suffix = nullToEmpty(LuckPermsHook.getSuffix(player));
        String nameColor = resolveNameColor(player, prefix, defaults, section);
        String tagFragment = resolveTag(plugin, player);
        String displayName = player.getName();

        String killsIcon = setting(defaults, section, "kills-icon", "🗡");
        String teamIcon = setting(defaults, section, "team-icon", "👥");
        String killsIconColor = setting(defaults, section, "kills-icon-color", "&#FF0000");
        String killsColor = setting(defaults, section, "kills-color", "&#FF0000");
        String teamIconColor = setting(defaults, section, "team-icon-color", "&#55AAFF");
        String teamColor = setting(defaults, section, "team-color", "&#55AAFF");
        String teamNoTeam = setting(defaults, section, "team-no-team", "No Team");
        String moneyColor = setting(defaults, section, "money-color", "&#55FF55");
        String moneyIcon = setting(defaults, section, "money-icon", "$");
        String separator = setting(defaults, section, "separator", " &#888888┃ ");

        String text = line;
        text = text.replace("{prefix}", prefix)
                .replace("{suffix}", suffix)
                .replace("{player}", displayName)
                .replace("{player_name}", displayName)
                .replace("{name_color}", nameColor)
                .replace("{prefix_color}", nameColor)
                .replace("{tag}", tagFragment);

        String killsValue = String.valueOf(resolveKills(plugin, player));
        String teamName = resolveTeamName(plugin, player, teamNoTeam);
        String killsIconResolved = killsIconColor + killsIcon;
        String teamIconResolved = teamIconColor + teamIcon;
        String money = resolveMoney(plugin, player, defaults, section);
        String moneyRaw = resolveMoneyRaw(plugin, player);

        text = text.replace("{kills}", killsValue)
                .replace("{team_name}", teamName)
                .replace("{money}", money)
                .replace("{money_raw}", moneyRaw)
                .replace("{kills_icon}", killsIconResolved)
                .replace("{team_icon}", teamIconResolved)
                .replace("{money_icon}", moneyIcon)
                .replace("{kills_icon_color}", killsIconColor)
                .replace("{kills_color}", killsColor)
                .replace("{team_icon_color}", teamIconColor)
                .replace("{team_color}", teamColor)
                .replace("{money_color}", moneyColor)
                .replace("{separator}", separator)
                .replace("{separator_line}", setting(defaults, section, "separator-line", "&#888888&m━━━━━━━━"));

        text = resolveTeamPlaceholders(plugin, player, text, teamNoTeam);

        text = text.replace("%luckperms_prefix%", prefix)
                .replace("%luckperms_suffix%", suffix)
                .replace("%player_name%", displayName)
                .replace("%player%", displayName);

        text = PapiHook.setPlaceholders(player, text);
        return text;
    }

    private static @NotNull String resolveTag(@NotNull RarUtils plugin, @NotNull Player player) {
        if (plugin.getPlayerTagService() == null) {
            return "";
        }
        return plugin.getPlayerTagService().getSelectedChatFragment(player.getUniqueId());
    }

    private static @NotNull String resolveNameColor(
            @NotNull Player player,
            @NotNull String prefix,
            @Nullable ConfigurationSection defaults,
            @NotNull ConfigurationSection section
    ) {
        String metaColor = LuckPermsHook.getNameColor(player);
        if (metaColor != null && !metaColor.isBlank()) {
            return metaColor;
        }
        String extracted = TextUtil.extractLastLegacyColor(prefix);
        if (extracted != null && !extracted.isBlank()) {
            return extracted;
        }
        return setting(defaults, section, "name-color-fallback", "&#FFFFFF");
    }

    private static int resolveKills(@NotNull RarUtils plugin, @NotNull Player player) {
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null) {
            return 0;
        }
        PlayerStats stats = statsService.get(player.getUniqueId());
        return stats != null ? stats.playerKills() : 0;
    }

    private static @NotNull String resolveTeamName(
            @NotNull RarUtils plugin,
            @NotNull Player player,
            @NotNull String noTeam
    ) {
        TeamService teamService = plugin.getTeamService();
        if (teamService == null) {
            return noTeam;
        }
        return teamService.getTeamByMember(player.getUniqueId())
                .map(Team::displayName)
                .orElse(noTeam);
    }

    private static @NotNull String resolveTeamPlaceholders(
            @NotNull RarUtils plugin,
            @NotNull Player player,
            @NotNull String text,
            @NotNull String noTeam
    ) {
        if (!text.contains("%rarutils_team")) {
            return text;
        }
        TeamService teamService = plugin.getTeamService();
        if (teamService == null) {
            return text.replace("%rarutils_team_name%", noTeam)
                    .replace("%rarutils_team_leader%", "—")
                    .replace("%rarutils_team_home%", "Not set")
                    .replace("%rarutils_team_scoreboard%", "&#FF9500" + noTeam);
        }
        return teamService.getTeamByMember(player.getUniqueId())
                .map(team -> text
                        .replace("%rarutils_team_name%", team.displayName())
                        .replace("%rarutils_team_tab%", "&#FF9500" + team.displayName())
                        .replace("%rarutils_team_leader%", teamService.resolveName(team.ownerUuid()))
                        .replace("%rarutils_team_home%", team.hasHome() ? "Set" : "Not set")
                        .replace("%rarutils_team_scoreboard%", "&#FF9500" + team.displayName()))
                .orElse(text.replace("%rarutils_team_name%", noTeam)
                        .replace("%rarutils_team_tab%", "&7" + noTeam)
                        .replace("%rarutils_team_leader%", "—")
                        .replace("%rarutils_team_home%", "Not set")
                        .replace("%rarutils_team_scoreboard%", "&#FF9500" + noTeam));
    }

    private static @NotNull String resolveMoneyRaw(@NotNull RarUtils plugin, @NotNull Player player) {
        if (!plugin.getFeatureManager().isEnabled("economy")) {
            return "";
        }
        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return "";
        }
        return economy.formatNumber(economy.getBalance(player));
    }

    private static @NotNull String resolveMoney(
            @NotNull RarUtils plugin,
            @NotNull Player player,
            @Nullable ConfigurationSection defaults,
            @NotNull ConfigurationSection section
    ) {
        if (!plugin.getFeatureManager().isEnabled("economy")) {
            return "";
        }
        if (boolSetting(defaults, section, "money-formatted", false)) {
            EconomyService economy = plugin.getEconomyService();
            if (economy == null) {
                return "";
            }
            return economy.format(economy.getBalance(player));
        }
        return resolveMoneyRaw(plugin, player);
    }

    private static @NotNull String setting(
            @Nullable ConfigurationSection defaults,
            @NotNull ConfigurationSection section,
            @NotNull String key,
            @NotNull String fallback
    ) {
        if (section.contains(key)) {
            return section.getString(key, fallback);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getString(key, fallback);
        }
        return fallback;
    }

    private static boolean boolSetting(
            @Nullable ConfigurationSection defaults,
            @NotNull ConfigurationSection section,
            @NotNull String key,
            boolean fallback
    ) {
        if (section.contains(key)) {
            return section.getBoolean(key);
        }
        if (defaults != null && defaults.contains(key)) {
            return defaults.getBoolean(key);
        }
        return fallback;
    }

    private static @NotNull String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
