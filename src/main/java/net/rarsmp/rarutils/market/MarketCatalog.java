package net.rarsmp.rarutils.market;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class MarketCatalog {

    private final Map<Integer, MarketTrade> bySlot = new HashMap<>();

    public void reload(FileConfiguration config) {
        bySlot.clear();
        ConfigurationSection trades = config.getConfigurationSection("trades");
        if (trades == null) {
            return;
        }
        for (String key : trades.getKeys(false)) {
            try {
                int slot = Integer.parseInt(key);
                ConfigurationSection section = trades.getConfigurationSection(key);
                if (section != null) {
                    bySlot.put(slot, MarketTrade.fromConfig(slot, section));
                }
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public Optional<MarketTrade> tradeAt(int slot) {
        return Optional.ofNullable(bySlot.get(slot));
    }

    public Map<Integer, MarketTrade> all() {
        return Map.copyOf(bySlot);
    }
}
