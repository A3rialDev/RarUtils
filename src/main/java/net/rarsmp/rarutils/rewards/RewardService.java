package net.rarsmp.rarutils.rewards;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;

public final class RewardService {

    private final RarUtils plugin;
    private final RewardRegistry registry;
    private final RewardRepository repository;

    public RewardService(RarUtils plugin, RewardRegistry registry, RewardRepository repository) {
        this.plugin = plugin;
        this.registry = registry;
        this.repository = repository;
    }

    public RewardRegistry registry() {
        return registry;
    }

    public RewardRepository repository() {
        return repository;
    }

    public long currentProgress(UUID uuid, RewardDefinition reward) {
        return switch (reward.type()) {
            case PLAYTIME -> totalPlaytimeMinutes(uuid);
            case MILESTONE_KILLS -> totalPlayerKills(uuid);
            case DAILY -> dailyStreak(uuid);
        };
    }

    public long totalPlaytimeMinutes(UUID uuid) {
        var stats = plugin.getPlayerStatsService();
        if (stats == null) {
            return 0L;
        }
        return stats.playtimeMinutes(uuid);
    }

    public long totalPlayerKills(UUID uuid) {
        var stats = plugin.getPlayerStatsService();
        if (stats == null) {
            return 0L;
        }
        var data = stats.get(uuid);
        return data != null ? data.playerKills() : 0L;
    }

    public int dailyStreak(UUID uuid) {
        refreshDailyStreak(uuid);
        return repository.getDaily(uuid).streak();
    }

    public int nextDailyDay(UUID uuid) {
        int streak = dailyStreak(uuid);
        if (streak >= 30) {
            return 30;
        }
        return streak + 1;
    }

    public boolean claimedDailyToday(UUID uuid) {
        PlayerDailyRewardData data = repository.getDaily(uuid);
        return todayString().equals(data.lastClaimDate());
    }

    public boolean canClaimDailyToday(UUID uuid) {
        refreshDailyStreak(uuid);
        PlayerDailyRewardData data = repository.getDaily(uuid);
        if (data.streak() >= 30 && !todayString().equals(data.lastClaimDate())) {
            data.streak(0);
            data.lastClaimDate("");
            repository.saveDaily(uuid, data);
        }
        if (data.streak() >= 30 && todayString().equals(data.lastClaimDate())) {
            return false;
        }
        return !todayString().equals(data.lastClaimDate());
    }

    private void refreshDailyStreak(UUID uuid) {
        PlayerDailyRewardData data = repository.getDaily(uuid);
        if (data.streak() <= 0 || data.lastClaimDate().isBlank()) {
            return;
        }
        LocalDate today = LocalDate.now();
        LocalDate last = parseDate(data.lastClaimDate());
        if (last == null) {
            return;
        }
        if (last.isBefore(today.minusDays(1))) {
            data.streak(0);
            data.lastClaimDate("");
            repository.saveDaily(uuid, data);
        }
    }

    public boolean isClaimed(UUID uuid, String rewardId) {
        RewardDefinition reward = registry.reward(rewardId);
        if (reward != null && reward.type() == RewardType.DAILY) {
            return reward.target() <= dailyStreak(uuid);
        }
        return repository.isClaimed(uuid, rewardId);
    }

    public boolean isClaimed(UUID uuid, RewardDefinition reward) {
        return isClaimed(uuid, reward.id());
    }

    public boolean canClaim(Player player, RewardDefinition reward) {
        if (isClaimed(player.getUniqueId(), reward)) {
            return false;
        }
        if (reward.type() == RewardType.DAILY) {
            return canClaimDailyToday(player.getUniqueId())
                    && reward.target() == nextDailyDay(player.getUniqueId());
        }
        return currentProgress(player.getUniqueId(), reward) >= reward.target();
    }

    public boolean claim(Player player, RewardDefinition reward) {
        UUID uuid = player.getUniqueId();
        if (isClaimed(uuid, reward)) {
            return false;
        }

        if (reward.type() == RewardType.DAILY) {
            if (!canClaimDailyToday(player.getUniqueId())) {
                MessageUtil.sendFeature(player, plugin.getRewardsConfig(), "daily-already-claimed");
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return false;
            }
            if (reward.target() != nextDailyDay(uuid)) {
                MessageUtil.sendFeature(player, plugin.getRewardsConfig(), "daily-not-ready",
                        "{day}", String.valueOf(nextDailyDay(uuid)));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return false;
            }
            markDailyClaim(uuid, (int) reward.target());
        } else {
            long current = currentProgress(uuid, reward);
            if (current < reward.target()) {
                sendNotEnough(player, reward, reward.target() - current);
                return false;
            }
            repository.markClaimed(uuid, reward.id());
        }

        grantRewards(player, reward);
        MessageUtil.sendFeature(player, plugin.getRewardsConfig(), "reward-claimed",
                "{reward}", reward.name());
        return true;
    }

    private void markDailyClaim(UUID uuid, int day) {
        PlayerDailyRewardData data = repository.getDaily(uuid);
        data.streak(day);
        data.lastClaimDate(todayString());
        repository.saveDaily(uuid, data);
    }

    public void sendNotEnough(Player player, RewardDefinition reward, long remaining) {
        if (reward.type() == RewardType.DAILY) {
            if (claimedDailyToday(player.getUniqueId())) {
                MessageUtil.sendFeature(player, plugin.getRewardsConfig(), "daily-already-claimed");
            } else if (reward.target() > nextDailyDay(player.getUniqueId())) {
                MessageUtil.sendFeature(player, plugin.getRewardsConfig(), "daily-not-ready",
                        "{day}", String.valueOf(nextDailyDay(player.getUniqueId())));
            } else {
                MessageUtil.sendFeature(player, plugin.getRewardsConfig(), "daily-locked");
            }
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            return;
        }
        String key = reward.type() == RewardType.PLAYTIME ? "need-more-playtime" : "need-more-kills";
        String amount = "&#FFFF00" + remaining;
        MessageUtil.sendFeature(player, plugin.getRewardsConfig(), key,
                "{amount}", amount,
                "{remaining}", String.valueOf(remaining));
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
    }

    private void grantRewards(Player player, RewardDefinition reward) {
        if (reward.shardsReward() > 0 && plugin.getShardBalanceService() != null) {
            plugin.getShardBalanceService().addShards(player.getUniqueId(), reward.shardsReward());
        }
        if (reward.moneyReward() > 0) {
            EconomyService economy = plugin.getEconomyService();
            if (economy != null) {
                economy.addBalance(player, reward.moneyReward());
            }
        }
        for (String command : reward.commands()) {
            String parsed = command
                    .replace("{player}", player.getName())
                    .replace("{uuid}", player.getUniqueId().toString());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }
    }

    public static String formatTarget(RewardDefinition reward) {
        if (reward.type() == RewardType.DAILY) {
            return "Day " + reward.target();
        }
        if (reward.type() == RewardType.PLAYTIME) {
            long minutes = reward.target();
            if (minutes >= 1440 && minutes % 1440 == 0) {
                return (minutes / 1440) + " day" + (minutes / 1440 == 1 ? "" : "s");
            }
            if (minutes >= 60 && minutes % 60 == 0) {
                return (minutes / 60) + " hour" + (minutes / 60 == 1 ? "" : "s");
            }
            return minutes + " min";
        }
        return reward.target() + " kills";
    }

    private static String todayString() {
        return LocalDate.now().toString();
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
