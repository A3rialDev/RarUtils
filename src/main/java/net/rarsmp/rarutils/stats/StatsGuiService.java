package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.UUID;

public final class StatsGuiService {

    private final RarUtils plugin;

    public StatsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName) {
        FileConfiguration config = plugin.getStatsConfig();
        PlayerStats stats = plugin.getPlayerStatsService().getOrCreate(targetUuid, targetName);
        int size = config.getInt("gui.size", 45);

        String title = config.getString("gui.title", "&8Stats — {player}")
                .replace("{player}", targetName);

        StatsHolder holder = new StatsHolder(targetUuid);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());

        inventory.setItem(config.getInt("gui.head-slot", 15), playerHead(targetUuid, targetName, stats));

        putStat(inventory, config, "player-kills", stats, Material.DIAMOND_SWORD,
                "&#FF5555", String.valueOf(stats.playerKills()));
        putStat(inventory, config, "deaths", stats, Material.SKELETON_SKULL,
                "&#AAAAAA", String.valueOf(stats.deaths()));
        putStat(inventory, config, "kd-ratio", stats, Material.NETHERITE_SWORD,
                "&#FFD700", formatRatio(stats.killDeathRatio()));
        putStat(inventory, config, "mob-kills", stats, Material.ZOMBIE_HEAD,
                "&#55FF55", String.valueOf(stats.mobKills()));
        putStat(inventory, config, "playtime", stats, Material.CLOCK,
                "&#55AAFF", plugin.getPlayerStatsService().formatPlaytime(stats.playtimeSeconds()));
        putStat(inventory, config, "blocks-broken", stats, Material.IRON_PICKAXE,
                "&#FF8900", String.valueOf(stats.blocksBroken()));

        EconomyService economy = plugin.getEconomyService();
        if (economy != null) {
            double balance = economy.getBalance(targetUuid);
            putStat(inventory, config, "balance", stats, Material.EMERALD,
                    "&#55FF55", economy.format(balance));
        }

        inventory.setItem(config.getInt("gui.leaderboard-slot", 40), namedItem(Material.GOLDEN_SWORD,
                "&#FFD700&lLeaderboards", List.of(
                        "&8Stats",
                        "&7",
                        "&#2BA9FBInformation:",
                        "&#FFFFFFView top players",
                        "&7",
                        "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to open")));

        viewer.openInventory(inventory);
    }

    private void putStat(Inventory inventory, FileConfiguration config, String key, PlayerStats stats,
                         Material fallback, String accent, String value) {
        ConfigurationSection section = config.getConfigurationSection("gui.stats." + key);
        int slot = section != null ? section.getInt("slot", -1) : -1;
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        Material material = section != null
                ? Material.matchMaterial(section.getString("material", fallback.name()))
                : fallback;
        if (material == null) {
            material = fallback;
        }
        String label = section != null ? section.getString("name", key) : key;
        inventory.setItem(slot, namedItem(material, accent + "&l" + label, List.of(
                "&8Stats",
                "&7",
                "&#2BA9FBInformation:",
                "&#FFFFFF" + label + ": " + accent + value)));
    }

    private ItemStack playerHead(UUID uuid, String name, PlayerStats stats) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
            meta.displayName(TextUtil.parseGuiItemName("&#2BA9FB&l" + name));
            meta.lore(TextUtil.parseGuiLoreList(List.of(
                    "&8Stats",
                    "&7",
                    "&#2BA9FBInformation:",
                    "&#FFFFFFKills: &#FF5555" + stats.playerKills(),
                    "&#FFFFFFDeaths: &#AAAAAA" + stats.deaths(),
                    "&#FFFFFFMob Kills: &#55FF55" + stats.mobKills(),
                    "&#FFFFFFPlaytime: &#55AAFF"
                            + plugin.getPlayerStatsService().formatPlaytime(stats.playtimeSeconds()))));
            head.setItemMeta(meta);
        }
        return head;
    }

    private static String formatRatio(double ratio) {
        return String.format("%.2f", ratio);
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler() {
        return namedItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
    }
}
