package net.rarsmp.rarutils.economy;



import net.rarsmp.rarutils.RarUtils;

import org.bukkit.entity.Player;



import java.util.Locale;

import java.util.Map;

import java.util.UUID;

import java.util.concurrent.ConcurrentHashMap;



public final class EconomyService {



    private final RarUtils plugin;

    private final EconomyRepository repository;

    private final Map<UUID, Double> cache = new ConcurrentHashMap<>();



    public EconomyService(RarUtils plugin, EconomyRepository repository) {

        this.plugin = plugin;

        this.repository = repository;

    }

    public EconomyRepository getRepository() {
        return repository;
    }



    public void loadPlayer(Player player) {

        UUID uuid = player.getUniqueId();

        double starting = plugin.getEconomyConfig().getDouble("settings.starting-balance", 1000.0);

        repository.loadBalance(uuid).thenAccept(optional -> {

            if (optional.isPresent()) {

                cache.put(uuid, optional.get());

                return;

            }

            cache.put(uuid, starting);

            repository.createAccount(uuid, player.getName(), starting);

            logHistory(uuid, player.getName(), uuid, player.getName(), EconomyHistoryType.STARTING,

                    starting, starting, "Starting balance");

        });

    }



    public void unloadPlayer(Player player) {

        UUID uuid = player.getUniqueId();

        Double balance = cache.remove(uuid);

        if (balance != null) {

            repository.saveBalance(uuid, player.getName(), balance);

        }

    }



    public double getBalance(UUID uuid) {

        return cache.getOrDefault(uuid, 0.0);

    }



    public double getBalance(Player player) {

        return getBalance(player.getUniqueId());

    }



    public boolean hasBalance(UUID uuid, double amount) {

        return getBalance(uuid) >= amount;

    }



    public void setBalance(UUID uuid, double amount) {

        setBalance(uuid, "unknown", amount);

    }



    public void setBalance(UUID uuid, String username, double amount) {

        cache.put(uuid, Math.max(0.0, amount));

        repository.saveBalance(uuid, username, Math.max(0.0, amount));

        if (plugin.getLeaderboardRankAnnouncementService() != null) {
            plugin.getLeaderboardRankAnnouncementService().scheduleRefresh();
        }

    }



    public void addBalance(UUID uuid, double amount) {

        setBalance(uuid, getBalance(uuid) + amount);

    }



    public void addBalance(Player player, double amount) {

        addBalance(player.getUniqueId(), amount);

    }



    public boolean removeBalance(UUID uuid, double amount) {

        if (!hasBalance(uuid, amount)) {

            return false;

        }

        setBalance(uuid, getBalance(uuid) - amount);

        return true;

    }



    public boolean removeBalance(Player player, double amount) {

        return removeBalance(player.getUniqueId(), amount);

    }



    public void adminSetBalance(UUID uuid, String username, double amount, UUID staffUuid, String staffName) {

        double safe = Math.max(0.0, amount);

        setBalance(uuid, username, safe);

        logHistory(uuid, username, staffUuid, staffName, EconomyHistoryType.ADMIN_SET, safe, safe,

                "Set balance to " + format(safe));

    }



    public void adminGiveBalance(UUID uuid, String username, double amount, UUID staffUuid, String staffName) {

        double next = getBalance(uuid) + amount;

        setBalance(uuid, username, next);

        logHistory(uuid, username, staffUuid, staffName, EconomyHistoryType.ADMIN_GIVE, amount, next,

                "Admin gave " + format(amount));

    }



    public boolean adminTakeBalance(UUID uuid, String username, double amount, UUID staffUuid, String staffName) {

        if (!hasBalance(uuid, amount)) {

            return false;

        }

        double next = getBalance(uuid) - amount;

        setBalance(uuid, username, next);

        logHistory(uuid, username, staffUuid, staffName, EconomyHistoryType.ADMIN_TAKE, amount, next,

                "Admin removed " + format(amount));

        return true;

    }



    public void logPay(Player sender, Player target, double amount) {

        double senderBalance = getBalance(sender);

        double targetBalance = getBalance(target);

        logHistory(sender.getUniqueId(), sender.getName(), sender.getUniqueId(), sender.getName(),

                EconomyHistoryType.PAY_SENT, amount, senderBalance,

                "Paid " + target.getName() + " " + format(amount));

        logHistory(target.getUniqueId(), target.getName(), sender.getUniqueId(), sender.getName(),

                EconomyHistoryType.PAY_RECEIVED, amount, targetBalance,

                "Received from " + sender.getName() + " " + format(amount));

    }



    public void logSell(Player player, double amount, double balanceAfter) {

        logHistory(player.getUniqueId(), player.getName(), player.getUniqueId(), player.getName(),

                EconomyHistoryType.SELL, amount, balanceAfter,

                "Sold items for " + format(amount));

    }



    private void logHistory(UUID targetUuid, String targetName, UUID actorUuid, String actorName,

                            EconomyHistoryType type, double amount, double balanceAfter, String detail) {

        if (plugin.getEconomyHistoryService() != null) {

            plugin.getEconomyHistoryService().log(targetUuid, targetName, actorUuid, actorName,

                    type, amount, balanceAfter, detail);

        }

    }



    public String format(double amount) {
        String symbol = plugin.getEconomyConfig().getString("settings.currency-symbol", "$");
        return symbol + formatNumber(amount);
    }

    public String formatNumber(double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount)) {
            return "0";
        }
        double value = Math.max(0.0, amount);
        if (value < 1000.0) {
            return formatCompact(value);
        }
        String[] units = {"k", "m", "b", "t", "q"};
        int unit = -1;
        while (value >= 1000.0 && unit < units.length - 1) {
            value /= 1000.0;
            unit++;
        }
        return formatCompact(value) + units[unit];
    }

    private static String formatCompact(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.05) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return trimDecimal(String.format(Locale.ROOT, "%.1f", value));
    }

    private static String trimDecimal(String formatted) {
        int dot = formatted.indexOf('.');
        if (dot < 0) {
            return formatted;
        }
        int end = formatted.length();
        while (end > dot + 1 && formatted.charAt(end - 1) == '0') {
            end--;
        }
        if (end == dot + 1) {
            return formatted.substring(0, dot);
        }
        return formatted.substring(0, end);
    }



    public void shutdown() {

        for (UUID uuid : cache.keySet()) {

            repository.saveBalance(uuid, "unknown", cache.get(uuid));

        }

        cache.clear();

        repository.close();

    }

}

