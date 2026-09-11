package net.rarsmp.rarutils.bounty;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BountyService {

    private final RarUtils plugin;
    private final Map<UUID, BountyEntry> bounties = new ConcurrentHashMap<>();

    public BountyService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void reload() {
        load();
    }

    public void load() {
        bounties.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("bounties", "data/bounties.yml");
        ConfigurationSection section = config.getConfigurationSection("bounties");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection entry = section.getConfigurationSection(key);
                if (entry == null) {
                    continue;
                }
                double amount = entry.getDouble("amount", 0.0);
                if (amount <= 0.0) {
                    continue;
                }
                String name = entry.getString("name", "Unknown");
                long updated = entry.getLong("updated-at", System.currentTimeMillis());
                bounties.put(uuid, new BountyEntry(uuid, name, amount, updated));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public List<BountyEntry> sorted() {
        List<BountyEntry> out = new ArrayList<>(bounties.values());
        out.sort(Comparator.comparingDouble(BountyEntry::amount).reversed()
                .thenComparing(entry -> entry.targetName().toLowerCase(Locale.ROOT)));
        return out;
    }

    public List<BountyEntry> search(String query) {
        List<BountyEntry> base = sorted();
        if (query == null || query.isBlank()) {
            return base;
        }
        String needle = query.toLowerCase(Locale.ROOT);
        return base.stream()
                .filter(entry -> entry.targetName().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    public double amountOn(UUID targetUuid) {
        BountyEntry entry = bounties.get(targetUuid);
        return entry != null ? entry.amount() : 0.0;
    }

    public boolean hasBounty(UUID targetUuid) {
        return amountOn(targetUuid) > 0.0;
    }

    public boolean addBounty(Player placer, UUID targetUuid, String targetName, double amount) {
        if (amount <= 0.0) {
            return false;
        }
        if (placer.getUniqueId().equals(targetUuid)) {
            MessageUtil.sendFeature(placer, plugin.getBountiesConfig(), "self-bounty");
            return false;
        }
        EconomyService economy = plugin.getEconomyService();
        if (economy == null || !economy.removeBalance(placer, amount)) {
            MessageUtil.sendFeature(placer, plugin.getBountiesConfig(), "insufficient");
            return false;
        }

        BountyEntry existing = bounties.get(targetUuid);
        double total = (existing != null ? existing.amount() : 0.0) + amount;
        String resolvedName = targetName != null && !targetName.isBlank()
                ? targetName
                : (existing != null ? existing.targetName() : "Unknown");
        bounties.put(targetUuid, new BountyEntry(targetUuid, resolvedName, total, System.currentTimeMillis()));
        saveAsync();

        String formatted = economy.format(amount);
        String totalFormatted = economy.format(total);
        MessageUtil.sendFeature(placer, plugin.getBountiesConfig(), "placed",
                "{player}", resolvedName, "{amount}", formatted, "{total}", totalFormatted);

        Player target = Bukkit.getPlayer(targetUuid);
        if (target != null) {
            MessageUtil.sendFeature(target, plugin.getBountiesConfig(), "target-notify",
                    "{amount}", totalFormatted);
        }
        return true;
    }

    public void handleKill(Player killer, Player victim) {
        if (killer == null || victim == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }
        BountyEntry entry = bounties.remove(victim.getUniqueId());
        if (entry == null || entry.amount() <= 0.0) {
            return;
        }
        saveAsync();
        EconomyService economy = plugin.getEconomyService();
        if (economy != null) {
            economy.addBalance(killer, entry.amount());
            MessageUtil.sendFeature(killer, plugin.getBountiesConfig(), "claimed",
                    "{player}", victim.getName(), "{amount}", economy.format(entry.amount()));
        }
        if (plugin.getBountiesConfig().getBoolean("broadcast-claims", true)) {
            String formatted = economy != null ? economy.format(entry.amount()) : String.valueOf(entry.amount());
            for (Player online : Bukkit.getOnlinePlayers()) {
                MessageUtil.sendFeature(online, plugin.getBountiesConfig(), "claimed-broadcast",
                        "{killer}", killer.getName(),
                        "{player}", victim.getName(),
                        "{amount}", formatted);
            }
        }
    }

    private void saveAsync() {
        plugin.getAsyncExecutor().debouncedSave("bounties-data", this::saveAll);
    }

    private void saveAll() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (BountyEntry entry : bounties.values()) {
            String path = "bounties." + entry.targetUuid();
            yaml.set(path + ".name", entry.targetName());
            yaml.set(path + ".amount", entry.amount());
            yaml.set(path + ".updated-at", entry.updatedAtMillis());
        }
        plugin.getYamlBlobStore().saveYamlSync("bounties", yaml);
    }
}
