package net.rarsmp.rarutils.market;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.LuckPermsHook;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class MarketService {

    private final RarUtils plugin;
    private final MarketCatalog catalog = new MarketCatalog();
    private final MarketRepository repository;

    public MarketService(RarUtils plugin) {
        this.plugin = plugin;
        this.repository = new MarketRepository(plugin);
        reload();
    }

    public void reload() {
        catalog.reload(plugin.getMarketConfig());
        repository.load();
        repository.syncDay(currentDayKey());
    }

    public MarketCatalog catalog() {
        return catalog;
    }

    public boolean hasPremium(Player player) {
        if (player.hasPermission("rarutils.market.premium")) {
            return true;
        }
        FileConfiguration config = plugin.getMarketConfig();
        List<String> premiumGroups = config.getStringList("premium-groups");
        if (premiumGroups.isEmpty()) {
            return false;
        }
        Set<String> groups = LuckPermsHook.getGroups(player);
        for (String group : groups) {
            for (String premium : premiumGroups) {
                if (group.equalsIgnoreCase(premium)) {
                    return true;
                }
            }
        }
        return false;
    }

    public int purchasesToday(UUID uuid, int slot) {
        repository.syncDay(currentDayKey());
        return repository.count(uuid, slot);
    }

    public PurchaseResult tryPurchase(Player player, MarketTrade trade) {
        repository.syncDay(currentDayKey());
        if (!hasPremium(player)) {
            return PurchaseResult.PREMIUM_REQUIRED;
        }
        int bought = repository.count(player.getUniqueId(), trade.slot());
        if (bought >= trade.maxPerDay()) {
            return PurchaseResult.LIMIT_REACHED;
        }
        if (countMaterial(player, trade.costMaterial()) < trade.costAmount()) {
            return PurchaseResult.INSUFFICIENT;
        }
        if (!hasSpace(player, trade.rewardMaterial(), trade.rewardAmount())) {
            return PurchaseResult.INVENTORY_FULL;
        }
        removeMaterial(player, trade.costMaterial(), trade.costAmount());
        giveMaterial(player, trade.rewardMaterial(), trade.rewardAmount());
        repository.increment(player.getUniqueId(), trade.slot());
        return PurchaseResult.SUCCESS;
    }

    public String countdownText() {
        Duration remaining = durationUntilReset();
        long hours = remaining.toHours();
        long minutes = remaining.toMinutesPart();
        long seconds = remaining.toSecondsPart();
        if (hours > 0) {
            return hours + "h " + minutes + "m " + seconds + "s";
        }
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }

    public String resetTimeLabel() {
        FileConfiguration config = plugin.getMarketConfig();
        int hour = config.getInt("reset.hour", 0);
        int minute = config.getInt("reset.minute", 0);
        return LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("HH:mm", Locale.US));
    }

    private Duration durationUntilReset() {
        FileConfiguration config = plugin.getMarketConfig();
        ZoneId zone = ZoneId.of(config.getString("reset.timezone", "UTC"));
        ZonedDateTime now = ZonedDateTime.now(zone);
        int hour = config.getInt("reset.hour", 0);
        int minute = config.getInt("reset.minute", 0);
        ZonedDateTime next = now.toLocalDate().atTime(hour, minute).atZone(zone);
        if (!next.isAfter(now)) {
            next = next.plusDays(1);
        }
        return Duration.between(now, next);
    }

    private String currentDayKey() {
        ZoneId zone = ZoneId.of(plugin.getMarketConfig().getString("reset.timezone", "UTC"));
        return ZonedDateTime.now(zone).toLocalDate().toString();
    }

    private int countMaterial(Player player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private void removeMaterial(Player player, Material material, int amount) {
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length && remaining > 0; i++) {
            ItemStack stack = contents[i];
            if (stack == null || stack.getType() != material) {
                continue;
            }
            int take = Math.min(remaining, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            if (stack.getAmount() <= 0) {
                contents[i] = null;
            }
            remaining -= take;
        }
        player.getInventory().setContents(contents);
    }

    private boolean hasSpace(Player player, Material material, int amount) {
        int maxStack = material.getMaxStackSize();
        int neededSlots = (amount + maxStack - 1) / maxStack;
        int free = 0;
        int partial = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack == null || stack.getType().isAir()) {
                free++;
            } else if (stack.getType() == material && stack.getAmount() < maxStack) {
                partial += maxStack - stack.getAmount();
            }
        }
        int capacity = free * maxStack + partial;
        return capacity >= amount;
    }

    private void giveMaterial(Player player, Material material, int amount) {
        ItemStack stack = new ItemStack(material, amount);
        var leftover = player.getInventory().addItem(stack);
        leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

    public enum PurchaseResult {
        SUCCESS,
        PREMIUM_REQUIRED,
        LIMIT_REACHED,
        INSUFFICIENT,
        INVENTORY_FULL
    }
}
