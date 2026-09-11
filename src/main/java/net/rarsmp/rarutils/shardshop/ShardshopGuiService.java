package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.tags.TagDefinition;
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

public final class ShardshopGuiService {

    private final RarUtils plugin;
    private final ShardshopCatalog catalog;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public ShardshopGuiService(RarUtils plugin) {
        this.plugin = plugin;
        this.catalog = new ShardshopCatalog(plugin);
    }

    public void reload() {
        catalog.reload(plugin.getShardshopConfig());
    }

    public ShardshopCatalog catalog() {
        return catalog;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    // --- Breadcrumb titles (website-style path that grows as you go into sub-menus) ---
    private static final String CRUMB = " › ";

    private String crumbRoot() {
        return TextUtil.stripLegacyColors(plugin.getShardshopConfig()
                .getString("shop-gui.main.title", "Gem Shop"));
    }

    private String crumbCosmetic() {
        return crumbRoot() + CRUMB + TextUtil.stripLegacyColors(plugin.getShardshopConfig()
                .getString("shop-gui.cosmetic-hub.title", "Cosmetic Shop"));
    }

    private String crumbExclusive() {
        return crumbRoot() + CRUMB + TextUtil.stripLegacyColors(plugin.getShardshopConfig()
                .getString("shop-gui.exclusive-hub.title", "Exclusive Shop"));
    }

    /**
     * Parent path for a category. Only the immediate parent hub is shown (not the full
     * root path) so titles never overflow the inventory title bar.
     */
    private String crumbParent(String categoryId) {
        if (isCosmeticHubCategory(categoryId)) {
            return TextUtil.stripLegacyColors(plugin.getShardshopConfig()
                    .getString("shop-gui.cosmetic-hub.title", "Cosmetic Shop"));
        }
        if (isExclusiveHubCategory(categoryId)) {
            return TextUtil.stripLegacyColors(plugin.getShardshopConfig()
                    .getString("shop-gui.exclusive-hub.title", "Exclusive Shop"));
        }
        return crumbRoot();
    }

    public void openMain(Player player) {
        FileConfiguration config = plugin.getShardshopConfig();
        int size = config.getInt("shop-gui.main.size", 27);
        ShardshopHolder holder = ShardshopHolder.main();
        Inventory inventory = Bukkit.createInventory(holder, size,
                TextUtil.parseGuiTitle(crumbRoot()));
        holder.bind(inventory);

        ConfigurationSection categories = config.getConfigurationSection("shop-gui.main.categories");
        String accent = config.getString("accent", "&#b347ff");
        if (categories != null) {
            for (String key : categories.getKeys(false)) {
                ConfigurationSection section = categories.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, categoryButton(section, accent));
            }
        }

        long balance = plugin.getShardBalanceService() != null
                ? plugin.getShardBalanceService().getBalance(player)
                : 0L;
        String formattedBalance = plugin.getShardBalanceService() != null
                ? plugin.getShardBalanceService().format(balance)
                : String.valueOf(balance);
        inventory.setItem(config.getInt("shop-gui.main.balance-slot", 18), balanceItem(formattedBalance, config));
        player.openInventory(inventory);
    }

    public void openExclusiveHub(Player player) {
        FileConfiguration config = plugin.getShardshopConfig();
        int size = config.getInt("shop-gui.exclusive-hub.size", 27);
        ShardshopHolder holder = ShardshopHolder.exclusiveHub();
        Inventory inventory = Bukkit.createInventory(holder, size,
                TextUtil.parseGuiTitle(crumbExclusive()));
        holder.bind(inventory);

        ConfigurationSection categories = config.getConfigurationSection("shop-gui.exclusive-hub.categories");
        String accent = config.getString("accent", "&#b347ff");
        if (categories != null) {
            for (String key : categories.getKeys(false)) {
                ConfigurationSection section = categories.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, categoryButton(section, accent));
            }
        }
        inventory.setItem(config.getInt("shop-gui.exclusive-hub.close-slot", 22), GuiCloseItems.build(plugin));
        player.openInventory(inventory);
    }

    public void openCosmeticHub(Player player) {
        FileConfiguration config = plugin.getShardshopConfig();
        int size = config.getInt("shop-gui.cosmetic-hub.size", 27);
        ShardshopHolder holder = ShardshopHolder.cosmeticHub();
        Inventory inventory = Bukkit.createInventory(holder, size,
                TextUtil.parseGuiTitle(crumbCosmetic()));
        holder.bind(inventory);

        ConfigurationSection categories = config.getConfigurationSection("shop-gui.cosmetic-hub.categories");
        String accent = config.getString("accent", "&#b347ff");
        if (categories != null) {
            for (String key : categories.getKeys(false)) {
                ConfigurationSection section = categories.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, categoryButton(section, accent));
            }
        }
        inventory.setItem(config.getInt("shop-gui.cosmetic-hub.close-slot", 22), GuiCloseItems.build(plugin));
        player.openInventory(inventory);
    }

    public String cosmeticHubCategoryForSlot(int slot) {
        ConfigurationSection categories = plugin.getShardshopConfig()
                .getConfigurationSection("shop-gui.cosmetic-hub.categories");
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

    public boolean isCosmeticHubCategory(String categoryId) {
        if (categoryId == null) {
            return false;
        }
        ConfigurationSection categories = plugin.getShardshopConfig()
                .getConfigurationSection("shop-gui.cosmetic-hub.categories");
        return categories != null && categories.contains(categoryId);
    }

    public String exclusiveHubCategoryForSlot(int slot) {
        ConfigurationSection categories = plugin.getShardshopConfig()
                .getConfigurationSection("shop-gui.exclusive-hub.categories");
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

    public boolean isExclusiveHubCategory(String categoryId) {
        if (categoryId == null) {
            return false;
        }
        ConfigurationSection categories = plugin.getShardshopConfig()
                .getConfigurationSection("shop-gui.exclusive-hub.categories");
        return categories != null && categories.contains(categoryId);
    }

    public void openCategory(Player player, String categoryId, int page) {
        int pages = catalog.pages(categoryId);
        int safePage = Math.max(1, Math.min(page, pages));
        String categoryName = TextUtil.stripLegacyColors(catalog.title(categoryId))
                .replace("{page}", String.valueOf(safePage))
                .replace("{pages}", String.valueOf(pages));
        String title = crumbParent(categoryId) + CRUMB + categoryName;

        FileConfiguration config = plugin.getShardshopConfig();
        int size = config.getInt("shop-gui.category.size", 45);
        ShardshopHolder holder = ShardshopHolder.category(categoryId, safePage);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        GuiUtil.applyOutlineFillers(inventory, filler());

        for (ShardshopItem item : catalog.itemsOnPage(categoryId, safePage)) {
            inventory.setItem(item.slot(), shopItemStack(item, player));
        }

        inventory.setItem(config.getInt("shop-gui.category.prev-slot", 36), navArrow("&#FF5555&lPrevious Page", true));
        inventory.setItem(config.getInt("shop-gui.category.close-slot", 40), GuiCloseItems.build(plugin));
        inventory.setItem(config.getInt("shop-gui.category.next-slot", 44), navArrow("&#55FF55&lNext Page", false));
        player.openInventory(inventory);
    }

    public void openPurchase(Player player, String categoryId, int page, String itemId) {
        ShardshopItem item = catalog.item(categoryId, itemId).orElse(null);
        if (item == null) {
            openCategory(player, categoryId, page);
            return;
        }
        FileConfiguration config = plugin.getShardshopConfig();
        int cancelSlot = config.getInt("shop-gui.purchase.cancel-slot", 11);
        int itemSlot = config.getInt("shop-gui.purchase.item-slot", 13);
        int confirmSlot = config.getInt("shop-gui.purchase.confirm-slot", 15);

        ShardshopHolder holder = ShardshopHolder.purchase(categoryId, page, itemId);
        Inventory inventory = Bukkit.createInventory(holder,
                config.getInt("shop-gui.purchase.size", 27),
                TextUtil.parseGuiTitle(config.getString("shop-gui.purchase.title", "Confirm Purchase")));
        holder.bind(inventory);

        inventory.setItem(itemSlot, confirmItemStack(item, player));
        inventory.setItem(cancelSlot, stainedPane(
                Material.RED_STAINED_GLASS_PANE,
                config.getString("shop-gui.purchase.cancel.name", "&#FF0000&lCancel"),
                config.getStringList("shop-gui.purchase.cancel.lore").isEmpty()
                        ? List.of(
                        "&8Gem Shop",
                        "&7",
                        "&#FF0000Information:",
                        "&7Return to the shop",
                        "&7",
                        TextUtil.guiClickLine("to cancel"))
                        : config.getStringList("shop-gui.purchase.cancel.lore")));
        inventory.setItem(confirmSlot, stainedPane(
                Material.LIME_STAINED_GLASS_PANE,
                config.getString("shop-gui.purchase.confirm.name", TextUtil.GUI_CONFIRM_COLOR + "&lConfirm"),
                buildConfirmLore(item, config)));

        player.openInventory(inventory);
    }

    private List<String> buildConfirmLore(ShardshopItem item, FileConfiguration config) {
        List<String> configured = config.getStringList("shop-gui.purchase.confirm.lore");
        if (!configured.isEmpty()) {
            List<String> resolved = new ArrayList<>();
            for (String line : configured) {
                resolved.add(line.replace("{price}", formatPrice(item.price())));
            }
            return resolved;
        }
        return List.of(
                "&8Gem Shop",
                "&7",
                TextUtil.guiConfirmInformationHeader(),
                "&7Buy for &#b347ff" + formatPrice(item.price()) + " &7gems",
                "&7",
                TextUtil.guiConfirmClickLine("to confirm"));
    }

    private ItemStack confirmItemStack(ShardshopItem item, Player player) {
        Material material = item.material();
        String displayName = item.displayName();
        String tagDescription = null;

        if (item.type() == ShardshopItem.Type.TAG && plugin.getPlayerTagService() != null) {
            material = Material.NAME_TAG;
            TagDefinition tag = plugin.getPlayerTagService().registry().get(item.tagId()).orElse(null);
            if (tag != null) {
                displayName = tag.formattedDisplay();
                tagDescription = tag.description();
            }
        }

        ItemStack stack = new ItemStack(material, Math.max(1, item.amount()));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(displayName));
            List<String> lore = new ArrayList<>();
            lore.add("&8Gem Shop");
            lore.add("&7");
            lore.add("&#b347ffInformation:");
            if (tagDescription != null && !tagDescription.isBlank()) {
                lore.add("&#FFFFFF" + tagDescription);
            } else if (item.type() == ShardshopItem.Type.ITEM) {
                lore.add("&#FFFFFFAmount: &#AAAAAA" + item.amount());
            }
            lore.add("&7");
            lore.add("&#b347ff● &fPrice &#b347ff" + formatPrice(item.price()));
            if (item.type() == ShardshopItem.Type.TAG && plugin.getPlayerTagService() != null
                    && plugin.getPlayerTagService().owns(player.getUniqueId(), item.tagId())) {
                lore.add("&#55FF55You already own this tag");
            }
            meta.lore(TextUtil.parseGuiLoreList(lore));
            if (item.type() == ShardshopItem.Type.TAG) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack shopItemStack(ShardshopItem item, Player player) {
        Material material = item.material();
        String displayName = item.displayName();
        String tagDescription = null;

        if (item.type() == ShardshopItem.Type.TAG && plugin.getPlayerTagService() != null) {
            material = Material.NAME_TAG;
            TagDefinition tag = plugin.getPlayerTagService().registry().get(item.tagId()).orElse(null);
            if (tag != null) {
                displayName = tag.formattedDisplay();
                tagDescription = tag.description();
            }
        }

        ItemStack stack = new ItemStack(material, Math.max(1, item.amount()));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(displayName));
            List<String> lore = new ArrayList<>();
            lore.add("&8Gem Shop");
            lore.add("&7");
            lore.add("&#b347ffInformation:");
            if (tagDescription != null && !tagDescription.isBlank()) {
                lore.add("&#FFFFFF" + tagDescription);
            } else if (item.type() == ShardshopItem.Type.ITEM) {
                lore.add("&#FFFFFFAmount: &#AAAAAA" + item.amount());
            }
            lore.add("&7");
            lore.add("&#b347ff● &fPrice &#b347ff" + formatPrice(item.price()));
            if (item.type() == ShardshopItem.Type.TAG && plugin.getPlayerTagService() != null
                    && plugin.getPlayerTagService().owns(player.getUniqueId(), item.tagId())) {
                lore.add("&#55FF55You already own this tag");
            }
            appendQuickBuyLore(lore, player);
            lore.add("&7");
            if (isQuickBuyEnabled(player)) {
                lore.add(TextUtil.guiClickLine("to quick buy"));
            } else {
                lore.add(TextUtil.guiClickLine("to purchase"));
            }
            meta.lore(TextUtil.parseGuiLoreList(lore));
            if (item.type() == ShardshopItem.Type.TAG) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack balanceItem(String formattedBalance, FileConfiguration config) {
        ConfigurationSection section = config.getConfigurationSection("shop-gui.main.balance");
        Material material = Material.matchMaterial(section != null ? section.getString("material", "AMETHYST_SHARD") : "AMETHYST_SHARD");
        if (material == null) {
            material = Material.AMETHYST_SHARD;
        }
        String name = section != null
                ? section.getString("name", "&#b347ff&lYour Balance")
                : "&#b347ff&lYour Balance";
        List<String> lore = new ArrayList<>();
        if (section != null && !section.getStringList("lore").isEmpty()) {
            for (String line : section.getStringList("lore")) {
                lore.add(line.replace("{shards}", formattedBalance));
            }
        } else {
            lore.add("&8Gem Shop");
            lore.add("&7");
            lore.add("&#b347ffInformation:");
            lore.add("&#FFFFFFYou have &#b347ff" + formattedBalance + " &#FFFFFFgems");
        }
        return namedItem(material, name.replace("{shards}", formattedBalance), lore);
    }

    private String formatPrice(long price) {
        ShardBalanceService shards = plugin.getShardBalanceService();
        return shards != null ? shards.format(price) : String.valueOf(price);
    }

    private ItemStack categoryButton(ConfigurationSection section, String accent) {
        Material material = Material.matchMaterial(section.getString("material", "AMETHYST_SHARD"));
        if (material == null) {
            material = Material.AMETHYST_SHARD;
        }
        return namedItem(material, section.getString("name", accent + "&lShop"), section.getStringList("lore"));
    }

    private ItemStack navArrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, List.of(
                "&8Gem Shop", "&7", "&#b347ffInformation:",
                back ? "&fGo to the previous page" : "&fGo to the next page", "&7",
                TextUtil.guiClickLine("to navigate")));
    }

    private ItemStack stainedPane(Material material, String name, List<String> lore) {
        return namedItem(material, name, lore);
    }

    private ItemStack filler() {
        Material material = Material.matchMaterial(
                plugin.getShardshopConfig().getString("shop-gui.filler", "GRAY_STAINED_GLASS_PANE"));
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
            if (lore != null && !lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public String categoryForMainSlot(int slot) {
        ConfigurationSection categories = plugin.getShardshopConfig()
                .getConfigurationSection("shop-gui.main.categories");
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

    private boolean isQuickBuyEnabled(Player player) {
        return player != null
                && plugin.getPlayerSettingsService() != null
                && plugin.getPlayerSettingsService().getBooleanOrDefault(player, "shop-quick-buy", false);
    }

    private void appendQuickBuyLore(List<String> lore, Player player) {
        lore.add("&7");
        boolean enabled = isQuickBuyEnabled(player);
        List<String> lines = plugin.getShardshopConfig().getStringList(
                enabled ? "shop-gui.quick-buy.lines" : "shop-gui.quick-buy.lines-disabled");
        if (lines.isEmpty()) {
            if (enabled) {
                lore.add("&#b347ffQuick buy:");
                lore.add("&#FFFFFF&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to quick buy");
                lore.add("&#FFFFFFOr press &#b347ffQ &#FFFFFF/ keys &#b347ff1-9");
            } else {
                lore.add("&#888888Quick buy: &7Disabled");
                lore.add("&#888888Enable in &#FFFFFF/settings");
            }
            return;
        }
        lore.addAll(lines);
    }
}
