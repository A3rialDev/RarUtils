package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class StorePurchaseAnnouncementService {

    private final RarUtils plugin;
    private FileConfiguration config;

    public StorePurchaseAnnouncementService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/store-purchase.yml");
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    public void handlePurchase(String playerName, double amount, String packageName) {
        if (!isEnabled() || playerName == null || playerName.isBlank() || amount <= 0.0) {
            return;
        }
        double minimum = config.getDouble("minimum-amount", 20.0);
        if (amount < minimum) {
            return;
        }

        String safeName = playerName.trim();
        String safePackage = packageName == null || packageName.isBlank() ? "the server store" : packageName.trim();
        String formattedAmount = formatAmount(amount);
        String messageKey = amount >= minimum * 2.0 ? "broadcast-large" : "broadcast";

        String prefix = TextUtil.normalizePrefix(config.getString("prefix", "&#69FF47&lSTORE &#888888▶"));
        String accent = config.getString("accent", "&#69FF47");
        String body = config.getString("messages." + messageKey + ".message",
                "{prefix} &#FFFFFF{name} {accent}just purchased &#FFFFFF{amount} {accent}from the store!");
        MessageDelivery delivery = MessageDelivery.fromConfig(
                config.getString("messages." + messageKey + ".delivery", "CHAT"));

        body = body
                .replace("{prefix}", prefix)
                .replace("{accent}", accent)
                .replace("{name}", safeName)
                .replace("{amount}", formattedAmount)
                .replace("{package}", safePackage);

        for (Player online : Bukkit.getOnlinePlayers()) {
            MessageUtil.send(online, MessageUtil.format(prefix, body), delivery);
            SoundUtil.play(online, config, "announce");
        }

        plugin.getLogger().info("[Store] Announced purchase: " + safeName + " spent " + formattedAmount + " on " + safePackage);
    }

    private String formatAmount(double amount) {
        String symbol = config.getString("currency-symbol", "$");
        if (Math.abs(amount - Math.rint(amount)) < 0.001) {
            return symbol + String.format(Locale.US, "%.0f", amount);
        }
        return symbol + String.format(Locale.US, "%.2f", amount);
    }
}
