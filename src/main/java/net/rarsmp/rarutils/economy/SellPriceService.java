package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SellPriceService {

    private final RarUtils plugin;
    private final Map<Material, Double> prices = new EnumMap<>(Material.class);

    public SellPriceService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        prices.clear();
        File file = new File(plugin.getDataFolder(), "utils/gameplay/sell-prices.yml");
        if (!file.exists()) {
            plugin.saveResource("utils/gameplay/sell-prices.yml", false);
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (Material material : Material.values()) {
            if (!material.isItem() || material.isAir()) {
                continue;
            }
            if (material == Material.SPAWNER) {
                continue;
            }
            double configured = config.getDouble("prices." + material.name(), -1.0);
            double price = configured >= 0.0 ? configured : SellPriceDefaults.compute(material);
            price = Math.round(price);
            if (price > 0.0) {
                prices.put(material, price);
            }
        }
    }

    public double getPrice(Material material) {
        if (material == null || material.isAir()) {
            return 0.0;
        }
        return prices.getOrDefault(material, 0.0);
    }

    public List<PricedMaterial> allPriced() {
        List<PricedMaterial> list = new ArrayList<>(prices.size());
        for (Map.Entry<Material, Double> entry : prices.entrySet()) {
            list.add(new PricedMaterial(entry.getKey(), entry.getValue()));
        }
        return list;
    }

    public List<PricedMaterial> query(String search, WorthSort sort) {
        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<PricedMaterial> filtered = new ArrayList<>();
        for (PricedMaterial priced : allPriced()) {
            if (!needle.isEmpty()) {
                String label = formatMaterial(priced.material()).toLowerCase(Locale.ROOT);
                if (!priced.material().name().toLowerCase(Locale.ROOT).contains(needle) && !label.contains(needle)) {
                    continue;
                }
            }
            filtered.add(priced);
        }
        filtered.sort(comparator(sort));
        return filtered;
    }

    public int pageCount(int total, int pageSize) {
        if (pageSize <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(total / (double) pageSize));
    }

    public List<PricedMaterial> page(List<PricedMaterial> entries, int page, int pageSize) {
        if (entries.isEmpty() || pageSize <= 0) {
            return List.of();
        }
        int from = Math.max(0, page) * pageSize;
        if (from >= entries.size()) {
            return List.of();
        }
        int to = Math.min(entries.size(), from + pageSize);
        return entries.subList(from, to);
    }

    public static String formatMaterial(Material material) {
        if (material == null || material.isAir()) {
            return "";
        }
        String[] words = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder out = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) {
                out.append(word, 1, word.length());
            }
        }
        return out.isEmpty() ? material.name() : out.toString();
    }

    private static Comparator<PricedMaterial> comparator(WorthSort sort) {
        return switch (sort) {
            case NAME_Z_TO_A -> Comparator.comparing((PricedMaterial p) -> formatMaterial(p.material()))
                    .reversed();
            case PRICE_LOW_TO_HIGH -> Comparator.comparingDouble(PricedMaterial::price)
                    .thenComparing(p -> formatMaterial(p.material()));
            case PRICE_HIGH_TO_LOW -> Comparator.comparingDouble(PricedMaterial::price)
                    .reversed()
                    .thenComparing(p -> formatMaterial(p.material()));
            case NAME_A_TO_Z -> Comparator.comparing(p -> formatMaterial(p.material()));
        };
    }

    public record PricedMaterial(Material material, double price) {
    }
}
