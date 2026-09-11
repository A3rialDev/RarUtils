package net.rarsmp.rarutils.tags;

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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TagsGuiService {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public TagsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public void open(Player player) {
        open(player, TagsHolder.View.BROWSE, 0, "");
    }

    public void open(Player player, TagsHolder.View view, int page, String search) {
        PlayerTagService tagService = plugin.getPlayerTagService();
        if (tagService == null) {
            return;
        }
        FileConfiguration config = plugin.getTagsConfig();
        List<TagDefinition> tags = tagsForPlayer(tagService, player.getUniqueId(), view, search);
        List<Integer> contentSlots = contentSlots(config);
        int perPage = contentSlots.size();
        int pages = Math.max(1, (tags.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        String titleKey = view == TagsHolder.View.FAVORITES ? "gui.favorites-title" : "gui.title";
        String title = config.getString(titleKey, "&8Tags &7| Selector - {page}/{pages}")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        TagsHolder holder = new TagsHolder(view, safePage, search);
        int size = config.getInt("gui.size", 54);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ItemStack filler = filler(config);
        GuiUtil.applyOutlineFillers(inventory, filler);

        int clearSlot = controlSlot(config, "clear-slot", 3);
        int spySlot = controlSlot(config, "search-spy-slot", 4);
        int favSlot = controlSlot(config, "favorites-slot", 5);
        int prevSlot = controlSlot(config, "prev-slot", 48);
        int closeSlot = controlSlot(config, "close-slot", 49);
        int nextSlot = controlSlot(config, "next-slot", 50);

        inventory.setItem(controlSlot(config, "side-filler-left-slot", 0), filler);
        inventory.setItem(clearSlot, controlItem(config, "clear"));
        inventory.setItem(spySlot, controlItem(config, "search-spy"));
        inventory.setItem(favSlot, favoritesButton(view));
        inventory.setItem(controlSlot(config, "side-filler-right-slot", 7), filler);

        int from = safePage * perPage;
        UUID uuid = player.getUniqueId();
        for (int i = 0; i < contentSlots.size(); i++) {
            int absolute = from + i;
            if (absolute >= tags.size()) {
                continue;
            }
            TagDefinition tag = tags.get(absolute);
            inventory.setItem(contentSlots.get(i), tagItem(tagService, uuid, tag, view));
        }

        // Nav + close last so nothing can overwrite them (always visible, even on a single page).
        inventory.setItem(closeSlot, GuiCloseItems.build(plugin));
        inventory.setItem(prevSlot, controlItem(config, "prev"));
        inventory.setItem(nextSlot, controlItem(config, "next"));

        player.openInventory(inventory);
    }

    private List<TagDefinition> tagsForPlayer(PlayerTagService tagService, UUID uuid, TagsHolder.View view, String search) {
        List<TagDefinition> base = tagService.registry().search(search);
        List<TagDefinition> out = new ArrayList<>();
        for (TagDefinition tag : base) {
            if (isHiddenTag(tag.id())) {
                continue;
            }
            if (view == TagsHolder.View.FAVORITES) {
                if (tagService.owns(uuid, tag.id())) {
                    out.add(tag);
                }
                continue;
            }
            if (tagService.owns(uuid, tag.id())) {
                out.add(tag);
            }
        }
        if (view == TagsHolder.View.BROWSE) {
            out.sort((a, b) -> {
                boolean favA = tagService.isFavorite(uuid, a.id());
                boolean favB = tagService.isFavorite(uuid, b.id());
                if (favA != favB) {
                    return favA ? -1 : 1;
                }
                return a.id().compareTo(b.id());
            });
        }
        return out;
    }

    private boolean isHiddenTag(String tagId) {
        return tagId == null || tagId.isBlank() || tagId.equalsIgnoreCase("default");
    }

    public int contentSlotsPerPage() {
        return contentSlots(plugin.getTagsConfig()).size();
    }

    public List<Integer> contentSlots() {
        return contentSlots(plugin.getTagsConfig());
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
        String controlsPath = "gui.controls." + key;
        if (config.contains(controlsPath)) {
            return config.getInt(controlsPath, fallback);
        }
        return config.getInt("gui." + key, fallback);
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

    private ItemStack favoritesButton(TagsHolder.View view) {
        FileConfiguration config = plugin.getTagsConfig();
        ItemStack item = controlItem(config, "favorites");
        if (view == TagsHolder.View.FAVORITES) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.displayName(TextUtil.parseGuiItemName("&#FFD700&lFavorite Tags &#55FF55(Active)"));
                item.setItemMeta(meta);
            }
        }
        return item;
    }

    private ItemStack tagItem(PlayerTagService tagService, UUID uuid, TagDefinition tag, TagsHolder.View view) {
        boolean favorite = tagService.isFavorite(uuid, tag.id());
        boolean selected = tag.id().equals(tagService.getSelectedId(uuid));
        List<String> lore = new ArrayList<>();
        lore.add("&8Tags");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        lore.add("&#FFFFFF" + tag.description());
        lore.add("&7");
        lore.add("&#55AAFFStatus:");
        lore.add(selected
                ? "&#FFFF00▶ &#55FF55Equipped"
                : "&#FFFF00▶ &#E74C3CUnequipped");
        if (favorite) {
            lore.add("&#FFD700★ Favorited");
        }
        lore.add("&7");
        if (view == TagsHolder.View.FAVORITES) {
            lore.add(favorite
                    ? TextUtil.guiClickLine("to unfavorite")
                    : TextUtil.guiClickLine("to favorite"));
        } else if (selected) {
            lore.add(TextUtil.guiShiftClickLine("to favorite"));
        } else {
            lore.add(TextUtil.guiClickLine("to equip"));
            lore.add(TextUtil.guiShiftClickLine("to favorite"));
        }

        Material material = tag.material() != null ? tag.material() : Material.NAME_TAG;
        ItemStack item = namedItem(material, tag.formattedDisplay(), lore);
        if (selected) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                item.setItemMeta(meta);
            }
        }
        return item;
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

    public TagDefinition tagAtSlot(Player player, TagsHolder holder, int slot) {
        PlayerTagService tagService = plugin.getPlayerTagService();
        if (tagService == null) {
            return null;
        }
        List<Integer> slots = contentSlots();
        int index = slots.indexOf(slot);
        if (index < 0) {
            return null;
        }
        List<TagDefinition> tags = tagsForPlayer(tagService, player.getUniqueId(), holder.view(), holder.search());
        int absolute = holder.page() * slots.size() + index;
        if (absolute < 0 || absolute >= tags.size()) {
            return null;
        }
        return tags.get(absolute);
    }

    public int pages(Player player, TagsHolder holder) {
        PlayerTagService tagService = plugin.getPlayerTagService();
        if (tagService == null) {
            return 1;
        }
        int count = tagsForPlayer(tagService, player.getUniqueId(), holder.view(), holder.search()).size();
        return Math.max(1, (count + contentSlotsPerPage() - 1) / contentSlotsPerPage());
    }
}
