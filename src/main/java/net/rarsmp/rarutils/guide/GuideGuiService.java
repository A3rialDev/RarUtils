package net.rarsmp.rarutils.guide;

import net.rarsmp.rarutils.RarUtils;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class GuideGuiService {

    private final RarUtils plugin;
    private final List<String> itemOrder = new ArrayList<>();

    public GuideGuiService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        itemOrder.clear();
        FileConfiguration config = plugin.getGuideConfig();
        List<String> order = config.getStringList("gui.order");
        if (!order.isEmpty()) {
            itemOrder.addAll(order);
            return;
        }
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items != null) {
            itemOrder.addAll(items.getKeys(false));
        }
    }

    public void open(Player player) {
        FileConfiguration config = plugin.getGuideConfig();
        if (itemOrder.isEmpty()) {
            reload();
        }
        int size = config.getInt("gui.size", 45);
        String title = config.getString("gui.title", "&8Server Guide");

        GuideHolder holder = new GuideHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ConfigurationSection items = config.getConfigurationSection("gui.items");
        List<Integer> fallbackSlots = slotList(config);
        List<String> keys = orderedKeys(config);
        if (items != null) {
            for (int i = 0; i < keys.size(); i++) {
                String key = keys.get(i);
                ConfigurationSection section = items.getConfigurationSection(key);
                if (section == null || !isGuideItemVisible(section)) {
                    continue;
                }
                int slot = section.contains("slot")
                        ? section.getInt("slot")
                        : (i < fallbackSlots.size() ? fallbackSlots.get(i) : -1);
                if (slot >= 0 && slot < size) {
                    inventory.setItem(slot, buildItem(section));
                }
            }
        }

        player.openInventory(inventory);
    }

    private List<String> orderedKeys(FileConfiguration config) {
        if (!itemOrder.isEmpty()) {
            return itemOrder;
        }
        List<String> order = config.getStringList("gui.order");
        if (!order.isEmpty()) {
            return order;
        }
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items == null) {
            return List.of();
        }
        return new ArrayList<>(items.getKeys(false));
    }

    public String commandForSlot(int slot) {
        FileConfiguration config = plugin.getGuideConfig();
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items == null) {
            return null;
        }
        List<Integer> fallbackSlots = slotList(config);
        List<String> keys = orderedKeys(config);
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            ConfigurationSection section = items.getConfigurationSection(key);
            if (section == null || !isGuideItemVisible(section)) {
                continue;
            }
            int itemSlot = section.contains("slot")
                    ? section.getInt("slot")
                    : (i < fallbackSlots.size() ? fallbackSlots.get(i) : -1);
            if (itemSlot == slot) {
                return section.getString("command");
            }
        }
        return null;
    }

    public boolean isGuideItemSlot(int slot) {
        return commandForSlot(slot) != null;
    }

    private List<Integer> slotList(FileConfiguration config) {
        List<Integer> slots = config.getIntegerList("gui.slots");
        if (slots.isEmpty()) {
            slots = List.of(11, 12, 13, 14, 15, 20, 21, 22, 23, 24, 29, 30, 31, 32);
        }
        return slots;
    }

    private ItemStack buildItem(ConfigurationSection section) {
        Material material = Material.matchMaterial(section.getString("material", "BOOK"));
        if (material == null) {
            material = Material.BOOK;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fGuide")));
            List<String> lore = section.getStringList("lore");
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler(String materialName) {
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.BLACK_STAINED_GLASS_PANE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            item.setItemMeta(meta);
        }
        return item;
    }

    private boolean isGuideItemVisible(ConfigurationSection section) {
        String feature = section.getString("feature");
        if (feature == null || feature.isBlank()) {
            feature = featureForCommand(section.getString("command"));
        }
        if (feature == null || feature.isBlank()) {
            return true;
        }
        return plugin.getFeatureManager().isEnabled(feature);
    }

    private static String featureForCommand(String command) {
        if (command == null || command.isBlank()) {
            return null;
        }
        return switch (command.toLowerCase(Locale.ROOT)) {
            case "money", "pay", "eco", "sell", "worth", "moneyhistory" -> "economy";
            case "shop" -> "shop";
            case "coinflip" -> "coinflip";
            case "bounties", "bounty" -> "bounties";
            case "freemoney", "freerewards", "freeshards" -> "freemoney";
            default -> null;
        };
    }
}
