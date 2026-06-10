package net.rarsmp.rarutils.shop;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.GuiCloseItems;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ShopGuiService {

    private final RarUtils plugin;
    private final ShopCatalog catalog;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public ShopGuiService(RarUtils plugin) {
        this.plugin = plugin;
        this.catalog = new ShopCatalog(plugin);
    }

    public void reload() {
        catalog.reload(plugin.getShopConfig());
    }

    public ShopCatalog catalog() {
        return catalog;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public void openMain(Player player) {
        FileConfiguration config = plugin.getShopConfig();
        int size = config.getInt("gui.main.size", 27);
        ShopHolder holder = new ShopHolder(ShopHolder.View.MAIN);
        Component title = TextUtil.parse(config.getString("gui.main.title", "&8Shop"));
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, fillerPane());

        ConfigurationSection categories = config.getConfigurationSection("gui.main.categories");
        if (categories != null) {
            String accent = config.getString("accent", "&#FF8900");
            for (String key : categories.getKeys(false)) {
                ConfigurationSection section = categories.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, buildConfiguredItem(section, accent));
            }
        }

        player.openInventory(inventory);
    }

    public void openCategory(Player player, String categoryId, int page) {
        int pages = catalog.pages(categoryId);
        int safePage = Math.max(1, Math.min(page, pages));
        int size = catalog.size(categoryId);
        String titleTemplate = catalog.title(categoryId);
        String titleText = titleTemplate
                .replace("{page}", String.valueOf(safePage))
                .replace("{pages}", String.valueOf(pages));

        ShopHolder holder = new ShopHolder(ShopHolder.View.CATEGORY, categoryId, safePage);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parse(titleText));
        holder.bind(inventory);

        fillCategory(inventory, config(), categoryId, safePage, pages);

        player.openInventory(inventory);
    }

    public void openPurchase(Player player, String categoryId, int page, String itemId, int quantity, int stackMultiplier) {
        ShopItem item = catalog.item(categoryId, itemId).orElse(null);
        if (item == null) {
            openCategory(player, categoryId, page);
            return;
        }

        int maxStacks = config().getInt("gui.purchase.max-stacks", 9);
        int qty = clampQuantity(item, quantity);
        int stacks = Math.max(1, Math.min(stackMultiplier, maxStacks));

        ShopHolder holder = new ShopHolder(ShopHolder.View.PURCHASE, categoryId, page, itemId, qty, stacks);
        Inventory inventory = Bukkit.createInventory(holder,
                config().getInt("gui.purchase.size", 27),
                TextUtil.parse(config().getString("gui.purchase.title", "&8Confirm Purchase")));
        holder.bind(inventory);
        populatePurchase(inventory, holder, item, player);
        player.openInventory(inventory);
    }

    public void openStackSelect(Player player, String categoryId, int page, String itemId, int quantity) {
        ShopItem item = catalog.item(categoryId, itemId).orElse(null);
        if (item == null) {
            openPurchase(player, categoryId, page, itemId, quantity, 1);
            return;
        }

        FileConfiguration config = config();
        ShopHolder holder = new ShopHolder(ShopHolder.View.STACK_SELECT, categoryId, page, itemId, quantity, 1);
        Inventory inventory = Bukkit.createInventory(holder,
                config.getInt("gui.stack-select.size", 27),
                TextUtil.parse(config.getString("gui.stack-select.title", "&8Choose Stacks")));
        holder.bind(inventory);
        populateStackSelect(inventory, holder, item, player);
        player.openInventory(inventory);
    }

    public void populateStackSelect(Inventory inventory, ShopHolder holder, ShopItem item, Player player) {
        FileConfiguration config = config();
        GuiUtil.applyOutlineFillers(inventory, fillerPane());

        int qty = holder.quantity();
        EconomyService economy = plugin.getEconomyService();
        double balance = economy != null ? economy.getBalance(player) : 0;
        int maxStacks = config.getInt("gui.purchase.max-stacks", 9);
        List<Integer> slots = config.getIntegerList("gui.stack-select.slots");
        if (slots.isEmpty()) {
            slots = List.of(9, 10, 11, 12, 13, 14, 15, 16, 17);
        }

        for (int stacks = 1; stacks <= maxStacks && stacks - 1 < slots.size(); stacks++) {
            int slot = slots.get(stacks - 1);
            if (slot < 0 || slot >= inventory.getSize()) {
                continue;
            }
            double total = item.totalPrice(qty, stacks);
            boolean affordable = balance >= total;
            List<String> lore = new ArrayList<>();
            lore.add("&8Bulk Purchase");
            lore.add("&7");
            lore.add("&#FF8900Information:");
            lore.add("&#FFFFFFStacks: &#FF8900" + stacks + "x");
            lore.add("&#FFFFFFTotal items: &#FF8900" + (qty * stacks));
            lore.add("&#FFFFFFPrice: &#55FF55" + formatMoney(total));
            if (!affordable) {
                lore.add("&#FFFFFFNeed: &#FFFFFF" + formatMoney(total - balance) + " &#AAAAAAmore");
            }
            lore.add("&7");
            lore.add(affordable
                    ? "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to buy"
                    : "&#FF5555Insufficient funds");
            Material dye = affordable ? Material.LIME_DYE : Material.GRAY_DYE;
            inventory.setItem(slot, namedItem(dye, "&#FF8900&l" + stacks + "x Stacks", lore));
        }

        inventory.setItem(config.getInt("gui.stack-select.close-slot", 22), GuiCloseItems.build(plugin));
    }

    public void populatePurchase(Inventory inventory, ShopHolder holder, ShopItem item, Player player) {
        FileConfiguration config = config();
        GuiUtil.applyOutlineFillers(inventory, fillerPane());

        int qty = holder.quantity();
        int stacks = holder.stackMultiplier();
        double total = item.totalPrice(qty, stacks);
        EconomyService economy = plugin.getEconomyService();
        double balance = economy != null ? economy.getBalance(player) : 0;

        inventory.setItem(config.getInt("gui.purchase.item-slot", 13),
                purchaseDisplayItem(item, qty, stacks, total, balance));

        applyAdjustButtons(inventory, config, item, qty);

        int stackSlot = config.getInt("gui.purchase.stack-slot", 22);
        inventory.setItem(stackSlot, stackButton(stacks, config.getInt("gui.purchase.max-stacks", 9)));

        inventory.setItem(config.getInt("gui.purchase.cancel-slot", 21), dyeButton(
                Material.RED_DYE, "&#FF0000&lCancel", List.of(
                        "&8Purchase",
                        "&7",
                        "&#FF0000Information:",
                        "&fCancel this purchase")));
        inventory.setItem(config.getInt("gui.purchase.confirm-slot", 23), dyeButton(
                Material.LIME_DYE, "&#55FF55&lConfirm", List.of(
                        "&8Purchase",
                        "&7",
                        "&#55FF55Information:",
                        "&fBuy for &#55FF55" + formatMoney(total))));

        inventory.setItem(config.getInt("gui.purchase.back-slot", 18),
                GuiCloseItems.build(plugin));
    }

    private void applyAdjustButtons(Inventory inventory, FileConfiguration config, ShopItem item, int qty) {
        int max = item.maxQuantity();
        boolean fullStack = max >= 64;
        List<Integer> minusSlots = config.getIntegerList("gui.purchase.minus-slots");
        List<Integer> minusAmounts = config.getIntegerList("gui.purchase.minus-amounts");
        List<Integer> plusSlots = config.getIntegerList("gui.purchase.plus-slots");
        List<Integer> plusAmounts = config.getIntegerList("gui.purchase.plus-amounts");

        for (int i = 0; i < minusSlots.size() && i < minusAmounts.size(); i++) {
            int amount = minusAmounts.get(i);
            if (amount > max) {
                continue;
            }
            boolean show = (amount == 64 && fullStack) || qty >= amount;
            if (show) {
                inventory.setItem(minusSlots.get(i), dyeButton(Material.RED_DYE,
                        "&#FF0000&lREMOVE", List.of(
                                "&8Purchase",
                                "&7",
                                "&#FF0000Information:",
                                "&fRemove &#FFFFFF" + amount)));
            }
        }
        for (int i = 0; i < plusSlots.size() && i < plusAmounts.size(); i++) {
            int amount = plusAmounts.get(i);
            if (amount > max) {
                continue;
            }
            boolean isLast = i == plusAmounts.size() - 1;
            if ((amount == 64 && fullStack) || qty + amount <= max) {
                inventory.setItem(plusSlots.get(i), dyeButton(Material.LIME_DYE,
                        "&#55FF55&lADD", List.of(
                                "&8Purchase",
                                "&7",
                                "&#55FF55Information:",
                                "&fAdd &#FFFFFF" + amount)));
            } else if (qty < max && isLast) {
                inventory.setItem(plusSlots.get(i), dyeButton(Material.LIME_DYE,
                        "&#55FF55&lADD", List.of(
                                "&8Purchase",
                                "&7",
                                "&#55FF55Information:",
                                "&fSet to max &#FFFFFF" + max)));
            }
        }
    }

    private ItemStack purchaseDisplayItem(ShopItem item, int qty, int stacks, double total, double balance) {
        ItemStack stack = new ItemStack(item.material(), Math.min(qty, item.material().getMaxStackSize()));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(catalog.prettyItemName(item)));
            List<String> loreLines = new ArrayList<>();
            loreLines.add("&8Shop Item");
            loreLines.add("&7");
            loreLines.add("&#FF8900Information:");
            loreLines.add("&#FFFFFFQuantity: &#FF8900" + qty);
            loreLines.add("&#FFFFFFStacks: &#FF8900" + stacks);
            loreLines.add("&#FFFFFFPrice: &#55FF55" + formatMoney(total));
            if (balance < total) {
                loreLines.add("&#FFFFFFNeed: &#FFFFFF" + formatMoney(total - balance) + " &#AAAAAAmore");
            } else {
                loreLines.add("&#FFFFFFBalance: &#AAAAAA" + formatMoney(balance));
            }
            meta.lore(TextUtil.parseGuiLoreList(loreLines));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack stackButton(int stacks, int maxStacks) {
        List<String> lore = List.of(
                "&8Bulk Purchase",
                "&7",
                "&#FF8900Information:",
                "&#FFFFFFCurrent stacks: &#FF8900" + stacks + "x",
                "&#FFFFFFChoose up to &#FF8900" + maxStacks + "x &#FFFFFFstacks",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to choose stacks");
        return namedItem(Material.CAULDRON, "&#FF8900&lStack Multiplier", lore);
    }

    public int clampQuantity(ShopItem item, int quantity) {
        return Math.max(1, Math.min(quantity, item.maxQuantity()));
    }

    private void fillCategory(Inventory inventory, FileConfiguration config, String categoryId, int page, int pages) {
        GuiUtil.applyOutlineFillers(inventory, fillerPane());

        EconomyService economy = plugin.getEconomyService();
        for (ShopItem item : catalog.itemsOnPage(categoryId, page)) {
            if (item.slot() < 0 || item.slot() >= inventory.getSize()) {
                continue;
            }
            inventory.setItem(item.slot(), shopItemStack(item, economy));
        }

        if (inventory.getSize() >= 54) {
            inventory.setItem(config.getInt("gui.category.prev-slot", 48), navArrow("&#FF8900&lPrevious Page", true));
            inventory.setItem(config.getInt("gui.category.close-slot", 49), GuiCloseItems.build(plugin));
            inventory.setItem(config.getInt("gui.category.next-slot", 50), navArrow("&#FF8900&lNext Page", false));
        } else {
            inventory.setItem(Math.min(inventory.getSize() - 1, 31), GuiCloseItems.build(plugin));
        }
    }

    private ItemStack shopItemStack(ShopItem item, EconomyService economy) {
        ItemStack stack = new ItemStack(item.material());
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(catalog.prettyItemName(item)));
            List<String> lore = new ArrayList<>();
            lore.add("&8Shop");
            lore.add("&7");
            lore.add("&#FF8900Information:");
            lore.add("&#FFFFFFPrice: &#55FF55" + formatMoney(item.price()) + " &#AAAAAAeach");
            lore.add("&7");
            lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to purchase");
            meta.lore(TextUtil.parseGuiLoreList(lore));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildConfiguredItem(ConfigurationSection section, String accent) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        String name = section.getString("name", accent + "&lShop");
        List<String> lore = section.getStringList("lore");
        return namedItem(material, name, lore);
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

    private ItemStack dyeButton(Material material, String name, List<String> lore) {
        return namedItem(material, name, lore);
    }

    private ItemStack navArrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, List.of(
                "&8Navigation",
                "&7",
                "&#FF8900Information:",
                back ? "&fGo to the previous page" : "&fGo to the next page",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to navigate"));
    }

    private ItemStack fillerPane() {
        Material material = Material.BLACK_STAINED_GLASS_PANE;
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            item.setItemMeta(meta);
        }
        return item;
    }

    public String formatMoney(double amount) {
        EconomyService economy = plugin.getEconomyService();
        return economy != null ? economy.format(amount) : "$" + amount;
    }

    private FileConfiguration config() {
        return plugin.getShopConfig();
    }

    public int categorySlot(FileConfiguration config, String categoryId) {
        ConfigurationSection section = config.getConfigurationSection("gui.main.categories." + categoryId);
        return section != null ? section.getInt("slot", -1) : -1;
    }

    public String categoryForMainSlot(int slot) {
        ConfigurationSection categories = config().getConfigurationSection("gui.main.categories");
        if (categories == null) {
            return null;
        }
        for (String key : categories.getKeys(false)) {
            if (categories.getInt(key + ".slot", -1) == slot) {
                return key;
            }
        }
        return null;
    }
}
