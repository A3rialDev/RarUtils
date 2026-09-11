package net.rarsmp.rarutils.chatcolors;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatColorsGuiService {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();
    private final Set<UUID> returnToShardshop = ConcurrentHashMap.newKeySet();

    public ChatColorsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public void openFromShardshop(Player player) {
        returnToShardshop.add(player.getUniqueId());
        open(player);
    }

    public boolean shouldReturnToShardshop(Player player) {
        return returnToShardshop.contains(player.getUniqueId());
    }

    public void clearReturnToShardshop(Player player) {
        returnToShardshop.remove(player.getUniqueId());
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        PlayerChatColorService colors = plugin.getPlayerChatColorService();
        if (colors == null) {
            return;
        }
        FileConfiguration config = plugin.getChatColorsConfig();
        List<ChatColorDefinition> browse = browseColors(colors);
        List<Integer> contentSlots = contentSlots(config);
        int perPage = contentSlots.size();
        int pages = Math.max(1, (browse.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        String title = config.getString("gui.title", "&8Chat Colors &7| Shop - {page}/{pages}")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        ChatColorsHolder holder = new ChatColorsHolder(safePage);
        int size = config.getInt("gui.size", 54);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ItemStack filler = filler(config);
        GuiUtil.applyOutlineFillers(inventory, filler);

        int featuredSlot = controlSlot(config, "featured-slot", 0);
        int clearSlot = controlSlot(config, "clear-slot", 3);
        int infoSlot = controlSlot(config, "info-slot", 4);
        int equippedSlot = controlSlot(config, "equipped-slot", 5);
        int prevSlot = controlSlot(config, "prev-slot", 48);
        int closeSlot = controlSlot(config, "close-slot", 49);
        int nextSlot = controlSlot(config, "next-slot", 50);

        inventory.setItem(clearSlot, controlItem(config, "clear"));
        inventory.setItem(infoSlot, controlItem(config, "info"));
        inventory.setItem(equippedSlot, equippedItem(colors, player.getUniqueId()));
        inventory.setItem(closeSlot, GuiCloseItems.build(plugin));
        inventory.setItem(prevSlot, navItem(config, "prev"));
        inventory.setItem(nextSlot, navItem(config, "next"));

        colors.registry().featured().ifPresent(featured ->
                inventory.setItem(featuredSlot, colorItem(colors, player.getUniqueId(), featured, true)));

        int from = safePage * perPage;
        UUID uuid = player.getUniqueId();
        for (int i = 0; i < contentSlots.size(); i++) {
            int absolute = from + i;
            if (absolute >= browse.size()) {
                continue;
            }
            inventory.setItem(contentSlots.get(i), colorItem(colors, uuid, browse.get(absolute), false));
        }

        player.openInventory(inventory);
    }

    public List<ChatColorDefinition> browseColors(PlayerChatColorService service) {
        List<ChatColorDefinition> out = new ArrayList<>(service.registry().browseColors());
        out.sort(Comparator
                .comparingInt(this::browseTier)
                .thenComparingLong(ChatColorDefinition::price).reversed()
                .thenComparing(ChatColorDefinition::id));
        return out;
    }

    /** Rainbow & gradients first; free default colors last. */
    private int browseTier(ChatColorDefinition def) {
        return switch (def.type()) {
            case RAINBOW -> 0;
            case GRADIENT -> 1;
            case BOLD -> 2;
            case SOLID -> def.defaultOwned() ? 4 : 3;
        };
    }

    public int pages(PlayerChatColorService service) {
        int count = browseColors(service).size();
        return Math.max(1, (count + contentSlotsPerPage() - 1) / contentSlotsPerPage());
    }

    public int contentSlotsPerPage() {
        return contentSlots(plugin.getChatColorsConfig()).size();
    }

    public List<Integer> contentSlots() {
        return contentSlots(plugin.getChatColorsConfig());
    }

    public ChatColorDefinition colorAtSlot(Player player, ChatColorsHolder holder, int slot) {
        PlayerChatColorService service = plugin.getPlayerChatColorService();
        if (service == null) {
            return null;
        }
        FileConfiguration config = plugin.getChatColorsConfig();
        if (slot == controlSlot(config, "featured-slot", 0)) {
            return service.registry().featured().orElse(null);
        }
        List<Integer> slots = contentSlots();
        int index = slots.indexOf(slot);
        if (index < 0) {
            return null;
        }
        List<ChatColorDefinition> browse = browseColors(service);
        int absolute = holder.page() * slots.size() + index;
        if (absolute < 0 || absolute >= browse.size()) {
            return null;
        }
        return browse.get(absolute);
    }

    public ItemStack colorItem(PlayerChatColorService service, UUID uuid, ChatColorDefinition color, boolean featured) {
        String accent = accent();
        boolean owned = service.owns(uuid, color.id()) || color.defaultOwned();
        boolean selected = color.id().equals(service.getSelectedId(uuid));
        List<String> lore = new ArrayList<>();
        lore.add("&8Chat Colors");
        lore.add("&7");
        lore.add(accent + "Information:");
        if (!color.description().isBlank()) {
            lore.add("&#FFFFFF" + color.description());
        }
        lore.add("&#FFFFFFPreview: " + color.previewSample());
        lore.add("&7");
        lore.add(accent + "Status:");
        if (selected) {
            lore.add("&#FFFF00▶ &#55FF55Equipped");
        } else if (owned) {
            lore.add("&#FFFF00▶ &#ff0000Unequipped");
        } else {
            lore.add("&#FFFF00▶ &#ff0000Not Owned");
            lore.add("&#FFFFFFCost: &#b347ff" + color.price() + " &#FFFFFFgems");
        }
        if (featured || color.type() == ChatColorType.RAINBOW || color.type() == ChatColorType.GRADIENT) {
            lore.add("&7");
            lore.add("&#FFD700★ Premium Chat Color");
        }
        lore.add("&7");
        if (!selected) {
            if (owned) {
                lore.add(TextUtil.guiClickLine("to equip"));
            } else {
                lore.add(TextUtil.guiClickLine("to purchase"));
            }
        }

        ItemStack item = namedItem(color.material(), formatItemName(color), lore);
        if (selected || featured || color.type() == ChatColorType.RAINBOW) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                item.setItemMeta(meta);
            }
        }
        return item;
    }

    public String formatItemName(ChatColorDefinition color) {
        if (color.type() == ChatColorType.RAINBOW || "rainbow".equalsIgnoreCase(color.id())) {
            return boldAllSegments(rainbowText("RAINBOW"));
        }
        if (color.type() == ChatColorType.GRADIENT) {
            return boldAllSegments(gradientText(gradientDisplayLabel(color.id()), color.gradient(), color.color()));
        }
        String label = color.id().replace('_', ' ').toUpperCase(Locale.ROOT);
        return color.color() + "&l" + label;
    }

    public String formatStatusName(ChatColorDefinition color) {
        if ("rainbow".equalsIgnoreCase(color.id())) {
            return rainbowText("Rainbow");
        }
        return switch (color.type()) {
            case GRADIENT -> gradientText(gradientDisplayLabel(color.id()), color.gradient(), color.color());
            case RAINBOW -> rainbowText("Rainbow");
            case BOLD, SOLID -> color.color() + friendlyLabel(color.id());
        };
    }

    private static String gradientDisplayLabel(String id) {
        String name = id;
        if (name.startsWith("gradient_")) {
            name = name.substring("gradient_".length());
        }
        return name.replace('_', ' ').toUpperCase(Locale.ROOT);
    }

    private static String friendlyLabel(String id) {
        if (id == null || id.isBlank()) {
            return "";
        }
        String[] parts = id.split("_");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                out.append(' ');
            }
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            out.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                out.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return out.toString();
    }

    private static String rainbowText(String text) {
        int[] colors = {0xFF5555, 0xFF8800, 0xFFFF55, 0x55FF55, 0x55AAFF, 0xAA55FF, 0xFF55FF};
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            out.append(String.format("&#%06X", colors[i % colors.length] & 0xFFFFFF));
            out.append(text.charAt(i));
        }
        return out.toString();
    }

    private static String gradientText(String text, List<String> gradient, String fallbackColor) {
        if (gradient == null || gradient.isEmpty()) {
            return fallbackColor + text;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            out.append(gradient.get(i % gradient.size()));
            out.append(text.charAt(i));
        }
        return out.toString();
    }

    private String boldAllSegments(String name) {
        if (name == null || name.isBlank()) {
            return "&l";
        }
        StringBuilder out = new StringBuilder(name.length() + 16);
        int index = 0;
        while (index < name.length()) {
            if (name.startsWith("&#", index) && index + 8 <= name.length()) {
                out.append(name, index, index + 8).append("&l");
                index += 8;
                continue;
            }
            if (name.startsWith("&", index) && index + 2 <= name.length()) {
                out.append(name, index, index + 2);
                index += 2;
                continue;
            }
            out.append(name.charAt(index));
            index++;
        }
        return out.toString();
    }

    private String accent() {
        return plugin.getChatColorsConfig().getString("accent", "&#b347ff");
    }

    private ItemStack equippedItem(PlayerChatColorService service, UUID uuid) {
        FileConfiguration config = plugin.getChatColorsConfig();
        String accent = accent();
        return service.getSelected(uuid)
                .map(selected -> {
                    List<String> lore = new ArrayList<>();
                    lore.add("&8Chat Colors");
                    lore.add("&7");
                    lore.add(accent + "Information:");
                    lore.add("&#FFFFFFYour currently equipped color");
                    lore.add("&7");
                    lore.add(accent + "Status:");
                    lore.add("&#FFFF00▶ " + formatStatusName(selected));
                    ItemStack item = namedItem(selected.material(), formatItemName(selected), lore);
                    ItemMeta meta = item.getItemMeta();
                    if (meta != null) {
                        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                        item.setItemMeta(meta);
                    }
                    return item;
                })
                .orElseGet(() -> {
                    ConfigurationSection section = config.getConfigurationSection("gui.items.equipped");
                    Material material = Material.matchMaterial(
                            section != null ? section.getString("material", "BARRIER") : "BARRIER");
                    if (material == null) {
                        material = Material.BARRIER;
                    }
                    String name = section != null
                            ? section.getString("name", accent + "&lCurrently Equipped")
                            : accent + "&lCurrently Equipped";
                    List<String> lore = new ArrayList<>();
                    if (section != null) {
                        for (String line : section.getStringList("lore")) {
                            lore.add(line.replace("{equipped}", "&#AAAAAANone"));
                        }
                    } else {
                        lore.add("&8Chat Colors");
                        lore.add("&7");
                        lore.add(accent + "Information:");
                        lore.add("&#AAAAAANone");
                    }
                    return namedItem(material, name, lore);
                });
    }

    private ItemStack navItem(FileConfiguration config, String key) {
        ConfigurationSection section = config.getConfigurationSection("gui.items." + key);
        Material material = Material.matchMaterial(section != null ? section.getString("material", "ARROW") : "ARROW");
        if (material == null) {
            material = Material.ARROW;
        }
        String name = section != null ? section.getString("name", key) : key;
        List<String> lore = section != null ? section.getStringList("lore") : List.of();
        return namedItem(material, name, lore);
    }

    private List<Integer> contentSlots(FileConfiguration config) {
        List<Integer> slots = config.getIntegerList("gui.content-slots");
        if (slots.isEmpty()) {
            return List.of(
                    10, 11, 12, 13, 14, 15, 16,
                    19, 20, 21, 22, 23, 24, 25,
                    28, 29, 30, 31, 32, 33, 34,
                    37, 38, 39, 40, 41, 42, 43);
        }
        return slots;
    }

    private int controlSlot(FileConfiguration config, String key, int fallback) {
        return config.getInt("gui.controls." + key, fallback);
    }

    private ItemStack controlItem(FileConfiguration config, String key) {
        ConfigurationSection section = config.getConfigurationSection("gui.items." + key);
        Material material = Material.matchMaterial(section != null ? section.getString("material", "PAPER") : "PAPER");
        if (material == null) {
            material = Material.PAPER;
        }
        String name = section != null ? section.getString("name", key) : key;
        List<String> lore = section != null ? section.getStringList("lore") : List.of();
        return namedItem(material, name, lore);
    }

    private ItemStack filler(FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of());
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
}
