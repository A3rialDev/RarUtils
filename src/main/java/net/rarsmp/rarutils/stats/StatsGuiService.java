package net.rarsmp.rarutils.stats;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.nametag.hook.PapiHook;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class StatsGuiService {

    private static final SimpleDateFormat FIRST_JOIN = new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH);

    private final RarUtils plugin;

    public StatsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName) {
        FileConfiguration config = plugin.getStatsConfig();
        PlayerStats stats = plugin.getPlayerStatsService().getOrCreate(targetUuid, targetName);
        int size = config.getInt("gui.size", 45);

        String title = config.getString("gui.title", "&8{player}'s Profile")
                .replace("{player}", targetName);
        String category = categoryLabel(config);

        StatsHolder holder = new StatsHolder(targetUuid);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ShardBalanceService shards = plugin.getShardBalanceService();
        String shardBalance = shards != null ? shards.format(shards.getBalance(targetUuid)) : "0";
        String team = resolveTeam(viewer, targetUuid, config);
        String firstJoin = formatFirstJoin(stats);

        inventory.setItem(config.getInt("gui.head-slot", 19),
                playerHead(targetUuid, targetName, stats, team, firstJoin, config, category));

        putStat(inventory, config, "player-kills", Material.IRON_SWORD,
                String.valueOf(stats.playerKills()), category);
        putStat(inventory, config, "shards", Material.AMETHYST_SHARD, shardBalance, category);
        putStat(inventory, config, "mob-kills", Material.ZOMBIE_HEAD,
                String.valueOf(stats.mobKills()), category);
        putStat(inventory, config, "playtime", Material.CLOCK,
                plugin.getPlayerStatsService().formatPlaytime(stats.playtimeSeconds()), category);
        putStat(inventory, config, "deaths", Material.MACE,
                String.valueOf(stats.deaths()), category);
        putStat(inventory, config, "kd-ratio", Material.NETHERITE_SWORD,
                String.format(Locale.ROOT, "%.2f", stats.killDeathRatio()), category);
        putStat(inventory, config, "max-killstreak", Material.DIAMOND_SWORD,
                String.valueOf(stats.maxKillstreak()), category);
        putStat(inventory, config, "blocks-broken", Material.DIAMOND_PICKAXE,
                String.valueOf(stats.blocksBroken()), category);
        putStat(inventory, config, "fish-caught", Material.FISHING_ROD,
                String.valueOf(stats.fishCaught()), category);
        putStat(inventory, config, "current-killstreak", Material.BLAZE_ROD,
                String.valueOf(stats.currentKillstreak()), category);
        putStat(inventory, config, "days-played", Material.CAKE,
                String.valueOf(daysSince(stats.firstJoinMillis())), category);
        putStat(inventory, config, "total-kills", Material.WITHER_SKELETON_SKULL,
                String.valueOf(stats.playerKills() + stats.mobKills()), category);

        inventory.setItem(leaderboardsSlot(), leaderboardsButton(category));

        viewer.openInventory(inventory);
    }

    public int leaderboardsSlot() {
        return plugin.getStatsConfig().getInt("gui.leaderboards-slot", 45);
    }

    private void putStat(Inventory inventory, FileConfiguration config, String key,
                         Material fallback, String value, String category) {
        ConfigurationSection section = config.getConfigurationSection("gui.stats." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        Material material = Material.matchMaterial(section.getString("material", fallback.name()));
        if (material == null) {
            material = fallback;
        }
        String label = section.getString("name", key);
        String accent = section.getString("accent", "&#2BA9FB");
        inventory.setItem(slot, statItem(material, label, accent, value, category));
    }

    private String categoryLabel(FileConfiguration config) {
        return config.getString("gui.category-label", "Profile");
    }

    private static long daysSince(long firstJoinMillis) {
        if (firstJoinMillis <= 0L) {
            return 0L;
        }
        return Math.max(0L, (System.currentTimeMillis() - firstJoinMillis) / 86_400_000L);
    }

    private ItemStack statItem(Material material, String label, String accent, String value, String category) {
        return namedItem(material, accent + "&l" + label, List.of(
                "&8" + category,
                "&7",
                "&#55AAFFInformation:",
                "&#FFFFFF" + label + ": " + accent + value));
    }

    private ItemStack playerHead(UUID uuid, String name, PlayerStats stats,
                                 String team, String firstJoin, FileConfiguration config, String category) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
            meta.displayName(TextUtil.parseGuiItemName("&#FF9500&l" + name));
            List<String> lore = new ArrayList<>();
            lore.add("&8" + category);
            lore.add("&7");
            lore.add("&#55AAFFInformation:");
            lore.add("&#FFFFFFTeam: &#55FF55" + team);
            lore.add("&#FFFFFFKills: &#FF5555" + stats.playerKills());
            lore.add("&#FFFFFFDeaths: &#AAAAAA" + stats.deaths());
            lore.add("&#FFFFFFMax Streak: &#E11B34" + stats.maxKillstreak());
            lore.add("&#FFFFFFK/D: &#FFD700" + String.format(Locale.ROOT, "%.2f", stats.killDeathRatio()));
            lore.add("&7");
            lore.add(config.getString("gui.first-join-line", "&#FFFF00▶ &#FFFF00First join: &#FFFFFF{date}")
                    .replace("{date}", firstJoin));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack leaderboardsButton(String category) {
        return namedItem(Material.NETHER_STAR, "&#FFD700&lLeaderboards", List.of(
                "&8" + category,
                "&7",
                "&#55AAFFInformation:",
                "&#FFFFFFView server leaderboards",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to open leaderboards"));
    }

    private String resolveTeam(Player viewer, UUID targetUuid, FileConfiguration config) {
        if (plugin.getTeamService() != null) {
            String teamName = plugin.getTeamService().getTeamName(targetUuid);
            if (teamName != null && !teamName.isBlank()) {
                return teamName;
            }
        }
        String template = config.getString("placeholders.team", "%team%");
        Player online = Bukkit.getPlayer(targetUuid);
        if (online != null && PapiHook.isPapi()) {
            String resolved = PapiHook.setPlaceholders(online, template);
            if (!resolved.equals(template) && !resolved.isBlank()) {
                return resolved;
            }
        }
        if (template.contains("%team%")) {
            return config.getString("defaults.no-team", "None");
        }
        return template;
    }

    private String formatFirstJoin(PlayerStats stats) {
        long millis = stats.firstJoinMillis();
        if (millis <= 0L) {
            return "Unknown";
        }
        return FIRST_JOIN.format(new Date(millis));
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler() {
        Material material = Material.matchMaterial(
                plugin.getStatsConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of());
    }
}
