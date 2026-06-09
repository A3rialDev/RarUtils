package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.staffhistory.StaffHistoryEntry;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistoryHolder;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import net.rarsmp.rarutils.staffhistory.StaffHistoryType;
import net.rarsmp.rarutils.service.StaffHistoryService;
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

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class StaffHistoryGuiService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final RarUtils plugin;

    public StaffHistoryGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName, int page, StaffHistorySort sort, StaffHistoryFilter filter) {
        open(viewer, targetUuid, targetName, page, sort, filter, "");
    }

    public void open(Player viewer, UUID targetUuid, String targetName, int page, StaffHistorySort sort, StaffHistoryFilter filter, String searchQuery) {
        FileConfiguration config = plugin.getStaffHistoryConfig();
        int size = config.getInt("gui.size", 54);
        int pageSize = config.getInt("gui.content-slots", 45);
        String safeSearch = searchQuery == null ? "" : searchQuery;

        StaffHistoryService service = plugin.getStaffHistoryService();
        List<StaffHistoryEntry> allEntries = service.query(targetUuid, filter, sort, safeSearch);
        int totalPages = service.pageCount(allEntries.size(), pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<StaffHistoryEntry> pageEntries = service.page(allEntries, safePage, pageSize);

        StaffHistoryHolder holder = new StaffHistoryHolder(targetUuid, targetName, safePage, sort, filter, safeSearch);
        String searchLabel = safeSearch.isBlank() ? "" : " &7[" + safeSearch + "]";
        String titleRaw = config.getString("gui.title", "&8Staff history: {user} {page}/{pages}")
                .replace("{user}", targetName + searchLabel)
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(titleRaw));
        holder.bind(inventory);

        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < size; i++) {
            inventory.setItem(i, filler);
        }

        for (int i = 0; i < pageEntries.size() && i < pageSize; i++) {
            inventory.setItem(i, buildEntryItem(config, pageEntries.get(i)));
        }

        addControls(inventory, config, safePage, totalPages, sort, filter, safeSearch);
        viewer.openInventory(inventory);
    }

    private void addControls(Inventory inventory, FileConfiguration config, int page, int totalPages, StaffHistorySort sort, StaffHistoryFilter filter, String searchQuery) {
        putControl(inventory, config, "previous-page", page > 0, sort, filter, searchQuery);
        putControl(inventory, config, "sort", true, sort, filter, searchQuery);
        putControl(inventory, config, "refresh", true, sort, filter, searchQuery);
        putControl(inventory, config, "filter", true, sort, filter, searchQuery);
        putControl(inventory, config, "search", true, sort, filter, searchQuery);
        putControl(inventory, config, "next-page", page + 1 < totalPages, sort, filter, searchQuery);
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key, boolean enabled, StaffHistorySort sort, StaffHistoryFilter filter, String searchQuery) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        ItemStack item = buildControlItem(section, enabled, sort, filter, searchQuery);
        inventory.setItem(slot, item);
    }

    private ItemStack buildControlItem(ConfigurationSection section, boolean enabled, StaffHistorySort sort, StaffHistoryFilter filter, String searchQuery) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fControl")));
        List<String> loreLines = enabled
                ? section.getStringList("lore")
                : section.getStringList("disabled-lore");
        if (loreLines.isEmpty()) {
            loreLines = section.getStringList("lore");
        }
        List<Component> lore = new ArrayList<>(loreLines.size());
        String searchDisplay = searchQuery.isBlank() ? "None" : searchQuery;
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{sort}", sort.displayName())
                    .replace("{filter}", filter.displayName())
                    .replace("{search}", searchDisplay)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack buildEntryItem(FileConfiguration config, StaffHistoryEntry entry) {
        String color = colorForEntry(config, entry);
        Material material = materialForEntry(entry);
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        String category = categoryName(entry.type());
        String itemName = entryItemName(entry);
        meta.displayName(TextUtil.parseGuiItemName("&#" + color + "&l" + itemName));

        List<String> template = config.getStringList("gui.entry-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&8{category}",
                    "&7",
                    "&#{color}Information",
                    "&f{detail}",
                    "&f{actor}",
                    "&fDate: &7{date}",
                    "&fWhen: &7{time}",
                    "&7",
                    "&#{color}{command}"
            );
        }

        List<Component> lore = new ArrayList<>(template.size());
        for (String line : template) {
            lore.add(TextUtil.parseGuiLore(applyPlaceholders(line, entry, color, category)));
        }
        meta.lore(lore);

        if (meta instanceof SkullMeta skullMeta && entry.type() == StaffHistoryType.WORLD_CHANGE) {
            skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(entry.targetUuid()));
            stack.setItemMeta(skullMeta);
        } else {
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private String applyPlaceholders(String line, StaffHistoryEntry entry, String color, String category) {
        return line
                .replace("{color}", color)
                .replace("{category}", category)
                .replace("{detail}", entry.detail())
                .replace("{staff}", entry.staffName())
                .replace("{actor}", displayActor(entry))
                .replace("{date}", formatDate(entry.timestamp()))
                .replace("{time}", formatRelativeTime(entry.timestamp()))
                .replace("{command}", displayCommand(entry));
    }

    private Material materialForEntry(StaffHistoryEntry entry) {
        if (entry.type() == StaffHistoryType.WORLD_CHANGE) {
            return Material.PLAYER_HEAD;
        }
        if (entry.type() == StaffHistoryType.EVENT) {
            return entry.positive() ? Material.LIME_DYE : Material.BONE;
        }
        return entry.positive() ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
    }

    private String entryItemName(StaffHistoryEntry entry) {
        if (entry.type() == StaffHistoryType.EVENT || entry.type() == StaffHistoryType.WORLD_CHANGE) {
            return entry.command().toUpperCase(Locale.ROOT);
        }
        return "COMMAND";
    }

    private String colorForEntry(FileConfiguration config, StaffHistoryEntry entry) {
        if (entry.type() == StaffHistoryType.WORLD_CHANGE) {
            return config.getString("gui.colors.world", "2ba9fb");
        }
        if (entry.type() == StaffHistoryType.EVENT) {
            return config.getString("gui.colors.event", "f69a29");
        }
        if (entry.positive()) {
            return config.getString("gui.colors.positive", "55f629");
        }
        return config.getString("gui.colors.negative", "aa0e0e");
    }

    private String categoryName(StaffHistoryType type) {
        return switch (type) {
            case GAMEMODE -> "Gamemode";
            case TELEPORT -> "Teleport";
            case CREATIVE -> "Creative";
            case SPECTATOR -> "Spectator";
            case WORLD_CHANGE -> "World Change";
            case EVENT -> "Event";
        };
    }

    private String displayCommand(StaffHistoryEntry entry) {
        if (entry.type() == StaffHistoryType.EVENT || entry.type() == StaffHistoryType.WORLD_CHANGE) {
            return entry.command();
        }
        return entry.command();
    }

    private String displayActor(StaffHistoryEntry entry) {
        if (entry.type() == StaffHistoryType.EVENT || entry.type() == StaffHistoryType.WORLD_CHANGE) {
            return "Server event";
        }
        return "By " + entry.staffName();
    }

    private String formatDate(long timestamp) {
        return DATE_FORMAT.format(Instant.ofEpochMilli(timestamp));
    }

    private String formatRelativeTime(long timestamp) {
        Duration duration = Duration.between(Instant.ofEpochMilli(timestamp), Instant.now());
        long seconds = Math.max(0, duration.getSeconds());
        if (seconds < 60) {
            return seconds + " seconds ago";
        }
        if (seconds < 3600) {
            return (seconds / 60) + " minutes ago";
        }
        if (seconds < 86400) {
            return (seconds / 3600) + " hours ago";
        }
        return (seconds / 86400) + " days ago";
    }

    private ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
