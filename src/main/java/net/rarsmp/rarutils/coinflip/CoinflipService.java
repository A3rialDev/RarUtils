package net.rarsmp.rarutils.coinflip;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CoinflipService {

    private final RarUtils plugin;
    private final Map<UUID, CoinflipEntry> active = new ConcurrentHashMap<>();
    private final Set<UUID> broadcastsDisabled = ConcurrentHashMap.newKeySet();
    private final Set<UUID> animating = ConcurrentHashMap.newKeySet();

    public CoinflipService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean hasActive(UUID playerId) {
        return active.containsKey(playerId);
    }

    public boolean isAnimating(UUID playerId) {
        return animating.contains(playerId);
    }

    public Optional<CoinflipEntry> get(UUID creatorId) {
        return Optional.ofNullable(active.get(creatorId));
    }

    public List<CoinflipEntry> sorted(CoinflipSort sort) {
        List<CoinflipEntry> list = new ArrayList<>(active.values());
        list.sort(sort.comparator());
        return list;
    }

    public boolean toggleBroadcasts(UUID playerId) {
        if (broadcastsDisabled.contains(playerId)) {
            broadcastsDisabled.remove(playerId);
            return true;
        }
        broadcastsDisabled.add(playerId);
        return false;
    }

    public boolean broadcastsEnabled(UUID playerId) {
        return !broadcastsDisabled.contains(playerId);
    }

    public boolean create(Player player, double amount) {
        EconomyService economy = plugin.getEconomyService();
        if (economy == null || amount <= 0) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        if (active.containsKey(uuid)) {
            return false;
        }
        if (!economy.hasBalance(player.getUniqueId(), amount)) {
            return false;
        }
        if (!economy.removeBalance(player, amount)) {
            return false;
        }
        active.put(uuid, new CoinflipEntry(uuid, player.getName(), amount, System.currentTimeMillis()));
        MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "created",
                "{amount}", economy.format(amount));
        broadcastCreated(player.getName(), amount);
        return true;
    }

    public boolean delete(Player player) {
        CoinflipEntry entry = active.remove(player.getUniqueId());
        if (entry == null) {
            return false;
        }
        EconomyService economy = plugin.getEconomyService();
        if (economy != null) {
            economy.addBalance(player, entry.amount());
            MessageUtil.sendFeature(player, plugin.getCoinflipConfig(), "deleted",
                    "{amount}", economy.format(entry.amount()));
        }
        return true;
    }

    public void beginMatch(Player challenger, CoinflipEntry entry) {
        UUID creatorId = entry.creatorId();
        active.remove(creatorId);
        animating.add(challenger.getUniqueId());
        animating.add(creatorId);

        Player creator = Bukkit.getPlayer(creatorId);
        if (creator == null || !creator.isOnline()) {
            refundAndCleanup(challenger, entry, entry.amount());
            animating.remove(challenger.getUniqueId());
            animating.remove(creatorId);
            return;
        }

        EconomyService economy = plugin.getEconomyService();
        if (economy == null || !economy.removeBalance(challenger, entry.amount())) {
            economy.addBalance(creator, entry.amount());
            animating.remove(challenger.getUniqueId());
            animating.remove(creatorId);
            return;
        }

        broadcastJoined(challenger.getName(), creator.getName(), entry.amount());
        plugin.getCoinflipGuiService().runAnimation(creator, challenger, entry.amount());
    }

    public void clearAnimating(UUID... ids) {
        for (UUID id : ids) {
            animating.remove(id);
        }
    }

    public void finishMatch(Player winner, Player loser, double betAmount) {
        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return;
        }
        double feePercent = plugin.getCoinflipConfig().getDouble("settings.fee-percent", 10.0);
        double pot = betAmount * 2.0;
        double payout = pot * (1.0 - (feePercent / 100.0));
        economy.addBalance(winner, payout);

        MessageUtil.sendFeature(winner, plugin.getCoinflipConfig(), "won",
                "{amount}", economy.format(payout));
        MessageUtil.sendFeature(loser, plugin.getCoinflipConfig(), "lost",
                "{amount}", economy.format(betAmount));
        broadcastWon(winner.getName(), loser.getName(), payout);

        animating.remove(winner.getUniqueId());
        animating.remove(loser.getUniqueId());
    }

    private void refundAndCleanup(Player challenger, CoinflipEntry entry, double amount) {
        EconomyService economy = plugin.getEconomyService();
        if (economy != null) {
            economy.addBalance(challenger, amount);
        }
    }

    private void broadcastCreated(String playerName, double amount) {
        String formatted = format(amount);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!broadcastsEnabled(online.getUniqueId())) {
                continue;
            }
            MessageUtil.sendFeature(online, plugin.getCoinflipConfig(), "broadcast-created",
                    "{player}", playerName, "{amount}", formatted);
        }
    }

    private void broadcastJoined(String playerName, String creatorName, double amount) {
        String formatted = format(amount);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!broadcastsEnabled(online.getUniqueId())) {
                continue;
            }
            MessageUtil.sendFeature(online, plugin.getCoinflipConfig(), "broadcast-joined",
                    "{player}", playerName, "{creator}", creatorName, "{amount}", formatted);
        }
    }

    private void broadcastWon(String winnerName, String loserName, double amount) {
        String formatted = format(amount);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!broadcastsEnabled(online.getUniqueId())) {
                continue;
            }
            MessageUtil.sendFeature(online, plugin.getCoinflipConfig(), "broadcast-won",
                    "{winner}", winnerName, "{loser}", loserName, "{amount}", formatted);
        }
    }

    private String format(double amount) {
        EconomyService economy = plugin.getEconomyService();
        return economy != null ? economy.format(amount) : String.valueOf(amount);
    }
}
