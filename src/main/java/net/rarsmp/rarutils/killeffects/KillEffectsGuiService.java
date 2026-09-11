package net.rarsmp.rarutils.killeffects;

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

/** Unified buy & equip shop for kill effects — mirrors ChatColorsGuiService. */
public final class KillEffectsGuiService {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();
    private final Set<UUID> returnToShardshop = ConcurrentHashMap.newKeySet();

    public KillEffectsGuiService(RarUtils plugin) {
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
        PlayerKillEffectService service = plugin.getPlayerKillEffectService();
        if (service == null) {
            return;
        }
        FileConfiguration config = plugin.getKillEffectsConfig();
        List<KillEffectDefinition> browse = browseEffects(service);
        List<Integer> contentSlots = contentSlots(config);
        int perPage = contentSlots.size();
        int pages = Math.max(1, (browse.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        String title = config.getString("gui.title", "&8Kill Effects {page}/{pages}")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));
        if (pages <= 1) {
            title = title.replace(" 1/1", "").replace("1/1", "").stripTrailing();
        }

        KillEffectsHolder holder = new KillEffectsHolder(safePage);
        int size = config.getInt("gui.size", 54);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ItemStack filler = filler(config);
        GuiUtil.applyOutlineFillers(inventory, filler);

        int clearSlot = controlSlot(config, "clear-slot", 3);
        int infoSlot = controlSlot(config, "info-slot", 4);
        int equippedSlot = controlSlot(config, "equipped-slot", 5);
        int prevSlot = controlSlot(config, "prev-slot", 48);
        int closeSlot = controlSlot(config, "close-slot", 49);
        int nextSlot = controlSlot(config, "next-slot", 50);

        inventory.setItem(clearSlot, controlItem(config, "clear"));
        inventory.setItem(infoSlot, controlItem(config, "info"));
        inventory.setItem(equippedSlot, equippedItem(service, player.getUniqueId()));
        inventory.setItem(closeSlot, GuiCloseItems.build(plugin));
        inventory.setItem(prevSlot, controlItem(config, "prev"));
        inventory.setItem(nextSlot, controlItem(config, "next"));

        int from = safePage * perPage;
        UUID uuid = player.getUniqueId();
        for (int i = 0; i < contentSlots.size(); i++) {
            int absolute = from + i;
            if (absolute >= browse.size()) {
                continue;
            }
            inventory.setItem(contentSlots.get(i), effectItem(service, uuid, browse.get(absolute)));
        }

        player.openInventory(inventory);
    }

    /** Every effect, flashiest tier first (like /chatcolor: premium first, free default last). */
    public List<KillEffectDefinition> browseEffects(PlayerKillEffectService service) {
        List<KillEffectDefinition> out = new ArrayList<>(service.registry().all());
        out.sort(Comparator
                .comparingInt(this::tierRank)
                .thenComparing(Comparator.comparingLong(KillEffectDefinition::price).reversed())
                .thenComparing(KillEffectDefinition::id));
        return out;
    }

    private int tierRank(KillEffectDefinition effect) {
        if (effect.defaultOwned()) {
            return 5;
        }
        return switch (effect.tier().toLowerCase(Locale.ROOT)) {
            case "legendary" -> 0;
            case "elite" -> 1;
            case "advanced" -> 2;
            default -> 3;
        };
    }

    public int pages(PlayerKillEffectService service) {
        int count = browseEffects(service).size();
        return Math.max(1, (count + contentSlotsPerPage() - 1) / contentSlotsPerPage());
    }

    public int contentSlotsPerPage() {
        return contentSlots(plugin.getKillEffectsConfig()).size();
    }

    public List<Integer> contentSlots() {
        return contentSlots(plugin.getKillEffectsConfig());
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

    private String accent(FileConfiguration config) {
        return config.getString("accent", "&#ff0000");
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

    private ItemStack effectItem(PlayerKillEffectService service, UUID uuid, KillEffectDefinition effect) {
        FileConfiguration config = plugin.getKillEffectsConfig();
        String accent = accent(config);
        boolean owned = service.owns(uuid, effect.id()) || effect.defaultOwned();
        boolean selected = effect.id().equals(service.getSelectedId(uuid));
        List<String> lore = new ArrayList<>();
        lore.add("&8Kill Effects");
        lore.add("&7");
        lore.add(accent + "Information:");
        if (!effect.description().isBlank()) {
            lore.add("&#FFFFFF" + effect.description());
        }
        lore.add("&#FFFFFFTier: " + tierColor(effect.tier()) + effect.tier());
        lore.add("&7");
        lore.add(accent + "Status:");
        if (selected) {
            lore.add("&#FFFF00▶ &#55FF55Equipped");
        } else if (owned) {
            lore.add("&#FFFF00▶ &#ff0000Unequipped");
        } else {
            lore.add("&#FFFF00▶ &#ff0000Not Owned");
            lore.add("&#FFFFFFCost: &#b347ff" + effect.price() + " &#FFFFFFgems");
        }
        lore.add("&7");
        if (!selected) {
            if (owned) {
                lore.add(TextUtil.guiClickLine("to equip"));
            } else {
                lore.add(TextUtil.guiClickLine("to purchase"));
            }
        }
        lore.add(TextUtil.guiShiftClickLine("to preview"));

        Material material = effect.material() != null ? effect.material() : Material.BLAZE_POWDER;
        ItemStack item = namedItem(material, effect.formattedDisplay(), lore);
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

    private String tierColor(String tier) {
        return switch (tier == null ? "" : tier.toLowerCase(Locale.ROOT)) {
            case "legendary" -> "&#FFD700";
            case "elite" -> "&#b347ff";
            case "advanced" -> "&#55AAFF";
            default -> "&#AAAAAA";
        };
    }

    private ItemStack equippedItem(PlayerKillEffectService service, UUID uuid) {
        FileConfiguration config = plugin.getKillEffectsConfig();
        String accent = accent(config);
        String selectedId = service.getSelectedId(uuid);
        KillEffectDefinition selected = service.registry().get(selectedId).orElse(null);
        if (selected != null) {
            List<String> lore = new ArrayList<>();
            lore.add("&8Kill Effects");
            lore.add("&7");
            lore.add(accent + "Information:");
            lore.add("&#FFFFFFYour currently equipped effect");
            lore.add("&7");
            lore.add(accent + "Status:");
            lore.add("&#FFFF00▶ " + selected.formattedDisplay());
            ItemStack item = namedItem(selected.material(), selected.formattedDisplay(), lore);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                item.setItemMeta(meta);
            }
            return item;
        }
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
        if (section != null && !section.getStringList("lore").isEmpty()) {
            for (String line : section.getStringList("lore")) {
                lore.add(line.replace("{equipped}", "&#AAAAAANone"));
            }
        } else {
            lore.add("&8Kill Effects");
            lore.add("&7");
            lore.add(accent + "Information:");
            lore.add("&#AAAAAANone");
        }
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

    public KillEffectDefinition effectAtSlot(Player player, KillEffectsHolder holder, int slot) {
        PlayerKillEffectService service = plugin.getPlayerKillEffectService();
        if (service == null) {
            return null;
        }
        List<Integer> slots = contentSlots();
        int index = slots.indexOf(slot);
        if (index < 0) {
            return null;
        }
        List<KillEffectDefinition> browse = browseEffects(service);
        int absolute = holder.page() * slots.size() + index;
        if (absolute < 0 || absolute >= browse.size()) {
            return null;
        }
        return browse.get(absolute);
    }

    public int pages(Player player) {
        PlayerKillEffectService service = plugin.getPlayerKillEffectService();
        if (service == null) {
            return 1;
        }
        return pages(service);
    }
}
