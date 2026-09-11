package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatHistoryHolder;
import net.rarsmp.rarutils.chatfilter.ChatViolation;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.chatfilter.ChatViolationView;
import net.rarsmp.rarutils.service.ChatFilterService;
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
import java.util.UUID;

public final class ChatHistoryGuiService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final RarUtils plugin;

    public ChatHistoryGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName, int page,
                     ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection gui = config.getConfigurationSection("gui.history");
        if (gui == null) {
            return;
        }

        ChatFilterService service = plugin.getChatFilterService();
        String safeSearch = searchQuery == null ? "" : searchQuery;
        int pageSize = gui.getInt("content-slots", 45);
        List<ChatViolation> all = service.queryForPlayer(targetUuid, sort, filter, safeSearch);
        int totalPages = service.pageCount(all.size(), pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<ChatViolation> pageEntries = service.page(all, safePage, pageSize);

        String searchLabel = safeSearch.isBlank() ? "" : " &7[" + safeSearch + "]";
        String titleRaw = gui.getString("title", "&8Chat history: {user} {page}/{pages}")
                .replace("{user}", targetName + searchLabel)
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        ChatHistoryHolder holder = new ChatHistoryHolder(targetUuid, targetName, safePage, sort, filter, safeSearch);
        Inventory inventory = Bukkit.createInventory(holder, gui.getInt("size", 54), TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        ConfigurationSection itemSection = gui.getConfigurationSection("item");
        for (int index = 0; index < pageEntries.size() && index < pageSize; index++) {
            inventory.setItem(index, buildViolationItem(itemSection, pageEntries.get(index), false));
        }
        addControls(inventory, gui, safePage, totalPages, sort, filter, safeSearch);
        viewer.openInventory(inventory);
    }

    public void openDetail(Player viewer, ChatViolation violation, ChatHistoryHolder parent) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection gui = config.getConfigurationSection("gui.detail");
        if (gui == null) {
            return;
        }

        String titleRaw = gui.getString("title", "&8Violation #{id}").replace("{id}", String.valueOf(violation.id()));
        ChatHistoryHolder holder = new ChatHistoryHolder(
                parent.targetUuid(),
                parent.targetName(),
                parent.page(),
                parent.sort(),
                parent.filter(),
                parent.searchQuery(),
                ChatHistoryHolder.View.DETAIL,
                violation.id(),
                parent.listSource()
        );
        Inventory inventory = Bukkit.createInventory(holder, gui.getInt("size", 27), TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        fillDetail(inventory);
        inventory.setItem(gui.getInt("head-slot", 13), buildHead(violation));
        inventory.setItem(gui.getInt("message-slot", 11), buildMessageItem(violation));
        inventory.setItem(gui.getInt("mute-slot", 15), buildMuteItem(gui.getConfigurationSection("mute"), violation));
        ConfigurationSection closeSection = gui.getConfigurationSection("close");
        if (closeSection != null) {
            inventory.setItem(gui.getInt("close-slot", 22), buildConfiguredItem(closeSection));
        }
        viewer.openInventory(inventory);
    }

    private void addControls(Inventory inventory, ConfigurationSection gui, int page, int totalPages,
                             ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        putControl(inventory, gui, "previous-page", page > 0, sort, filter, searchQuery);
        putControl(inventory, gui, "search", true, sort, filter, searchQuery);
        putControl(inventory, gui, "refresh", true, sort, filter, searchQuery);
        putControl(inventory, gui, "sort", true, sort, filter, searchQuery);
        putControl(inventory, gui, "next-page", page + 1 < totalPages, sort, filter, searchQuery);
    }

    private void putControl(Inventory inventory, ConfigurationSection gui, String key, boolean enabled,
                            ChatViolationSort sort, ChatViolationFilter filter, String searchQuery) {
        ConfigurationSection section = gui.getConfigurationSection("controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildControlItem(section, enabled, sort, filter, searchQuery));
    }

    private ItemStack buildControlItem(ConfigurationSection section, boolean enabled, ChatViolationSort sort,
                                       ChatViolationFilter filter, String searchQuery) {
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
        List<String> loreLines = enabled ? section.getStringList("lore") : section.getStringList("disabled-lore");
        if (loreLines.isEmpty()) {
            loreLines = section.getStringList("lore");
        }
        String searchDisplay = searchQuery.isBlank() ? "None" : searchQuery;
        ChatViolationView view = new ChatViolationView(filter, sort);
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{sort}", view.displayName())
                    .replace("{filter}", view.displayName())
                    .replace("{search}", searchDisplay)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    ItemStack buildViolationItem(ConfigurationSection section, ChatViolation violation, boolean showPlayer) {
        String materialName = section != null ? section.getString("material", "PAPER") : "PAPER";
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        String name = section != null ? section.getString("name", "&#ff5555&lBLOCKED WORD") : "&#ff5555&lBLOCKED WORD";
        meta.displayName(TextUtil.parseGuiItemName(applyPlaceholders(name, violation)));
        List<String> loreTemplate = section != null ? section.getStringList("lore") : List.of();
        if (!loreTemplate.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreTemplate.size());
            for (String line : loreTemplate) {
                lore.add(TextUtil.parseGuiLore(applyPlaceholders(line, violation)));
            }
            meta.lore(lore);
        }
        if (showPlayer && meta instanceof SkullMeta skullMeta) {
            skullMeta.setOwningPlayer(Bukkit.getOfflinePlayer(violation.playerUuid()));
            stack.setItemMeta(skullMeta);
        } else {
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildConfiguredItem(ConfigurationSection section) {
        Material material = Material.matchMaterial(section.getString("material", "SKULL_BANNER_PATTERN"));
        if (material == null) {
            material = Material.SKULL_BANNER_PATTERN;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&#FF0000&lClose")));
        List<String> loreLines = section.getStringList("lore");
        if (!loreLines.isEmpty()) {
            meta.lore(TextUtil.parseGuiLoreList(loreLines));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack buildHead(ChatViolation violation) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(violation.playerUuid()));
        meta.displayName(TextUtil.parseGuiItemName("&#ff5555&l" + violation.playerName()));
        meta.lore(TextUtil.parseGuiLoreList(List.of(
                "&8Player",
                "&7",
                "&#FFFF00Information:",
                "&fWord: &#ff5555" + violation.word(),
                "&7",
                "&#ff5555▶ &fDate: &7" + DATE_FORMAT.format(Instant.ofEpochMilli(violation.timestamp()))
        )));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack buildMessageItem(ChatViolation violation) {
        ItemStack stack = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName("&#ff5555&lMessage"));
        meta.lore(TextUtil.parseGuiLoreList(List.of(
                "&8Message",
                "&7",
                "&#FFFF00Information:",
                "&f\"" + truncate(violation.message(), 120) + "\""
        )));
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack buildMuteItem(ConfigurationSection section, ChatViolation violation) {
        String materialName = section != null ? section.getString("material", "RED_DYE") : "RED_DYE";
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.RED_DYE;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        String name = section != null ? section.getString("name", "&#ff5555&lMUTE PLAYER") : "&#ff5555&lMUTE PLAYER";
        meta.displayName(TextUtil.parseGuiItemName(name));
        List<String> loreTemplate = section != null ? section.getStringList("lore") : List.of();
        List<Component> lore = new ArrayList<>(loreTemplate.size());
        for (String line : loreTemplate) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{player}", violation.playerName())
                    .replace("{word}", violation.word())));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    String applyPlaceholders(String line, ChatViolation violation) {
        return line
                .replace("{player}", violation.playerName())
                .replace("{word}", violation.word())
                .replace("{message}", truncate(violation.message(), 48))
                .replace("{date}", DATE_FORMAT.format(Instant.ofEpochMilli(violation.timestamp())))
                .replace("{time}", formatRelativeTime(violation.timestamp()));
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

    private String truncate(String value, int max) {
        if (value.length() <= max) {
            return value;
        }
        return value.substring(0, max - 3) + "...";
    }

    private void fillDetail(Inventory inventory) {
        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }

    private ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
