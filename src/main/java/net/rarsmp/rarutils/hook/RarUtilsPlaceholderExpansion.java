package net.rarsmp.rarutils.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crate.ScheduledKeyAllService;
import net.rarsmp.rarutils.crate.CrateSystem;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.guard.RtpZoneService;
import net.rarsmp.rarutils.stats.PlayerStats;
import net.rarsmp.rarutils.stats.PlayerStatsService;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class RarUtilsPlaceholderExpansion extends PlaceholderExpansion {

    private final RarUtils plugin;

    public RarUtilsPlaceholderExpansion(RarUtils plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rarutils";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RarSMP";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        String key = params.toLowerCase(Locale.ROOT);

        // %rarutils_rtp_timer_<zoneid>% — countdown for a specific zone (usable in holograms)
        if (key.startsWith("rtp_timer_")) {
            String zoneId = key.substring("rtp_timer_".length());
            RtpZoneService rtp = plugin.getRtpZoneService();
            if (rtp == null) return "";
            int cd = rtp.getCountdown(zoneId);
            return cd < 0 ? "" : String.valueOf(cd);
        }

        // %rarutils_crate_keys_<crateid>% — virtual or physical key count for holograms
        if (key.startsWith("crate_keys_")) {
            String crateId = key.substring("crate_keys_".length());
            CrateSystem crates = plugin.getCrateSystem();
            if (crates == null || player == null) {
                return "0";
            }
            return String.valueOf(crates.getPlayerKeyCount(player, crateId));
        }

        // %rarutils_crate_keyname_<crateid>% — display name of the key item
        if (key.startsWith("crate_keyname_")) {
            String crateId = key.substring("crate_keyname_".length());
            CrateSystem crates = plugin.getCrateSystem();
            if (crates == null) {
                return "";
            }
            return crates.getKeyDisplayName(crateId);
        }

        return switch (key) {
            case "money", "balance", "money_formatted", "balance_formatted" -> formatMoney(player, true);
            case "money_raw", "balance_raw", "money_number", "balance_number" -> formatMoney(player, false);
            case "kills", "player_kills", "player-kills" -> formatKills(player);
            case "killstreak", "current_killstreak", "current-killstreak" -> formatCurrentKillstreak(player);
            case "max_killstreak", "max-killstreak", "killstreak_max" -> formatMaxKillstreak(player);
            case "keyall_timer", "keyall_next", "keyall_countdown" -> keyAllCountdown();
            case "keyall_seconds" -> keyAllSeconds();
            case "keyall_enabled" -> keyAllEnabled();
            case "shards", "shard_balance", "shardbalance" -> formatShards(player);
            case "afk_shard_timer", "afk_shards_timer", "next_shard" -> afkShardTimer(player);
            // %rarutils_rtp_timer% — countdown for the zone the player is currently in
            case "rtp_timer" -> {
                RtpZoneService rtp = plugin.getRtpZoneService();
                if (rtp == null || player == null) yield "";
                int cd = rtp.getCountdownForPlayer(player);
                yield cd < 0 ? "" : String.valueOf(cd);
            }
            // %rarutils_rtp_zone% — zone id the player is currently in
            case "rtp_zone" -> {
                RtpZoneService rtp = plugin.getRtpZoneService();
                if (rtp == null || player == null) yield "";
                String zone = rtp.getZoneId(player);
                yield zone != null ? zone : "";
            }
            case "coord_x", "display_x", "coords_x" -> player == null ? "0" : String.valueOf(coordX(player));
            case "coord_y", "display_y", "coords_y" -> player == null ? "0" : String.valueOf(coordY(player));
            case "coord_z", "display_z", "coords_z" -> player == null ? "0" : String.valueOf(coordZ(player));
            case "coords", "display_coords", "coord_display" -> player == null ? "0, 0, 0" : coordDisplay(player);
            default -> null;
        };
    }

    private @Nullable String keyAllCountdown() {
        ScheduledKeyAllService service = plugin.getScheduledKeyAllService();
        return service == null ? "" : service.getFormattedCountdown();
    }

    private @Nullable String keyAllSeconds() {
        ScheduledKeyAllService service = plugin.getScheduledKeyAllService();
        if (service == null) {
            return "";
        }
        long seconds = service.getSecondsUntilNext();
        return seconds < 0L ? "" : String.valueOf(seconds);
    }

    private @Nullable String keyAllEnabled() {
        ScheduledKeyAllService service = plugin.getScheduledKeyAllService();
        return service == null ? "false" : (service.isEnabled() ? "true" : "false");
    }

    private String formatShards(Player player) {
        if (plugin.getShardBalanceService() == null) {
            return "0";
        }
        return plugin.getShardBalanceService().format(player == null ? 0L : plugin.getShardBalanceService().getBalance(player));
    }

    private String afkShardTimer(Player player) {
        if (player == null || plugin.getAfkRewardService() == null) {
            return "";
        }
        return String.valueOf(plugin.getAfkRewardService().getSecondsUntilShard(player));
    }

    private String formatKills(Player player) {
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null || player == null) {
            return "0";
        }
        PlayerStats stats = statsService.get(player.getUniqueId());
        return String.valueOf(stats != null ? stats.playerKills() : 0);
    }

    private String formatCurrentKillstreak(Player player) {
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null || player == null) {
            return "0";
        }
        PlayerStats stats = statsService.get(player.getUniqueId());
        return String.valueOf(stats != null ? stats.currentKillstreak() : 0);
    }

    private String formatMaxKillstreak(Player player) {
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null || player == null) {
            return "0";
        }
        PlayerStats stats = statsService.get(player.getUniqueId());
        return String.valueOf(stats != null ? stats.maxKillstreak() : 0);
    }

    private String formatMoney(Player player, boolean withSymbol) {
        if (!plugin.getFeatureManager().isEnabled("economy")) {
            return "";
        }
        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return "";
        }
        double balance = player == null ? 0.0 : economy.getBalance(player);
        return withSymbol ? economy.format(balance) : economy.formatNumber(balance);
    }

    private int coordX(Player player) {
        net.rarsmp.rarutils.player.RandomCoordsService coords = plugin.getRandomCoordsService();
        if (coords == null) {
            return player.getLocation().getBlockX();
        }
        return coords.displayBlockX(player);
    }

    private int coordY(Player player) {
        net.rarsmp.rarutils.player.RandomCoordsService coords = plugin.getRandomCoordsService();
        if (coords == null) {
            return player.getLocation().getBlockY();
        }
        return coords.displayBlockY(player);
    }

    private int coordZ(Player player) {
        net.rarsmp.rarutils.player.RandomCoordsService coords = plugin.getRandomCoordsService();
        if (coords == null) {
            return player.getLocation().getBlockZ();
        }
        return coords.displayBlockZ(player);
    }

    private String coordDisplay(Player player) {
        net.rarsmp.rarutils.player.RandomCoordsService coords = plugin.getRandomCoordsService();
        if (coords == null) {
            var loc = player.getLocation();
            return loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ();
        }
        return coords.displayCoords(player);
    }
}
