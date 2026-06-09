package net.rarsmp.rarutils.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.crate.ScheduledKeyAllService;
import net.rarsmp.rarutils.economy.EconomyService;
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

        return switch (key) {
            case "money", "balance", "money_formatted", "balance_formatted" -> formatMoney(player, true);
            case "money_raw", "balance_raw", "money_number", "balance_number" -> formatMoney(player, false);
            case "keyall_timer", "keyall_next", "keyall_countdown" -> keyAllCountdown();
            case "keyall_seconds" -> keyAllSeconds();
            case "keyall_enabled" -> keyAllEnabled();
            case "shards", "shard_balance", "shardbalance" -> formatShards(player);
            case "afk_shard_timer", "afk_shards_timer", "next_shard" -> afkShardTimer(player);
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
        return String.valueOf(player == null ? 0L : plugin.getShardBalanceService().getBalance(player));
    }

    private String afkShardTimer(Player player) {
        if (player == null || plugin.getAfkRewardService() == null) {
            return "";
        }
        return String.valueOf(plugin.getAfkRewardService().getSecondsUntilShard(player));
    }

    private String formatMoney(Player player, boolean withSymbol) {
        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return withSymbol ? "$0" : "0";
        }
        double balance = player == null ? 0.0 : economy.getBalance(player);
        return withSymbol ? economy.format(balance) : economy.formatNumber(balance);
    }
}
