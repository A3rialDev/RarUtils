package net.rarsmp.rarutils.economy;

import net.rarsmp.rarutils.RarUtils;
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

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class EconomyHistoryGuiService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final RarUtils plugin;

    public EconomyHistoryGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName, int page) {
        FileConfiguration config = plugin.getEconomyHistoryConfig();
        int size = config.getInt("gui.size", 54);
        int pageSize = config.getInt("gui.content-slots", 45);

        EconomyHistoryService service = plugin.getEconomyHistoryService();
        List<EconomyHistoryEntry> allEntries = service.query(targetUuid);
        int totalPages = service.pageCount(allEntries.size(), pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<EconomyHistoryEntry> pageEntries = service.page(allEntries, safePage, pageSize);

        EconomyHistoryHolder holder = new EconomyHistoryHolder(targetUuid, targetName, safePage);
        String titleRaw = config.getString("gui.title", "&8Money history: {user} {page}/{pages}")
                .replace("{user}", targetName)
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < size; i++) {
            inventory.setItem(i, filler);
        }

        for (int i = 0; i < pageEntries.size() && i < pageSize; i++) {
            inventory.setItem(i, buildEntryItem(config, pageEntries.get(i)));
        }

        addControls(inventory, config, safePage, totalPages);
        viewer.openInventory(inventory);
    }

    private void addControls(Inventory inventory, FileConfiguration config, int page, int totalPages) {
        putControl(inventory, config, "previous-page", page > 0);
        putControl(inventory, config, "refresh", true);
        putControl(inventory, config, "next-page", page + 1 < totalPages);
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key, boolean enabled) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildControlItem(section, enabled));
    }

    private ItemStack buildControlItem(ConfigurationSection section, boolean enabled) {
        Material material = Material.matchMaterial(section.getString("material", "STONE"));
        if (material == null) {
            material = Material.STONE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fControl")));
        List<String> loreLines = enabled
                ? section.getStringList("lore")
                : section.getStringList("disabled-lore");
        if (loreLines.isEmpty()) {
            loreLines = section.getStringList("lore");
        }
        meta.lore(TextUtil.parseGuiLoreList(loreLines));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildEntryItem(FileConfiguration config, EconomyHistoryEntry entry) {
        EconomyHistoryService service = plugin.getEconomyHistoryService();
        String color = switch (entry.type()) {
            case PAY_SENT, ADMIN_TAKE -> config.getString("gui.colors.negative", "aa0e0e");
            case PAY_RECEIVED, SELL, ADMIN_GIVE, STARTING -> config.getString("gui.colors.positive", "2bfb33");
            case ADMIN_SET -> config.getString("gui.colors.admin", "f69a29");
        };

        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta == null) {
            return item;
        }

        String typeLabel = service.formatType(entry.type());
        meta.displayName(TextUtil.parseGuiItemName("&#" + color + typeLabel.substring(0, 1).toUpperCase() + typeLabel.substring(1)));

        List<String> loreTemplate = config.getStringList("gui.entry-lore");
        if (loreTemplate.isEmpty()) {
            loreTemplate = List.of(
                    "&8Transaction",
                    "&7",
                    "&#{color}Information:",
                    "&fType: &#{color}{type}",
                    "&fAmount: &#{color}{amount}",
                    "&fBalance: &#{color}{balance}",
                    "&7",
                    "&#{color}▶ &fBy: &7{actor}",
                    "&#{color}▶ &fWhen: &7{time}",
                    "&7",
                    "&7{detail}"
            );
        }

        List<String> lore = new ArrayList<>(loreTemplate.size());
        String formattedAmount = plugin.getEconomyService().format(entry.amount());
        String formattedBalance = plugin.getEconomyService().format(entry.balanceAfter());
        String time = DATE_FORMAT.format(Instant.ofEpochMilli(entry.timestamp()));
        for (String line : loreTemplate) {
            lore.add(line
                    .replace("{color}", color)
                    .replace("{amount}", formattedAmount)
                    .replace("{balance}", formattedBalance)
                    .replace("{actor}", entry.actorName())
                    .replace("{target}", entry.targetName())
                    .replace("{type}", typeLabel)
                    .replace("{time}", time)
                    .replace("{detail}", entry.detail() == null ? "" : entry.detail()));
        }
        meta.lore(TextUtil.parseGuiLoreList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack pane(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            item.setItemMeta(meta);
        }
        return item;
    }
}
