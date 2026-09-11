package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.tags.PlayerTagService;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public final class ShardshopGuiListener implements Listener {

    private final RarUtils plugin;

    public ShardshopGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShardshopHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);

        ShardshopGuiService gui = plugin.getShardshopGuiService();
        if (gui == null) {
            return;
        }

        if (holder.view() == ShardshopHolder.View.CATEGORY && tryQuickBuyCategory(player, gui, holder, event)) {
            return;
        }

        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (GuiUtil.isBlankFiller(clicked)) {
            return;
        }

        boolean handled = switch (holder.view()) {
            case MAIN -> handleMain(player, gui, event.getSlot());
            case EXCLUSIVE_HUB -> handleExclusiveHub(player, gui, event.getSlot());
            case COSMETIC_HUB -> handleCosmeticHub(player, gui, event.getSlot());
            case CATEGORY -> handleCategory(player, gui, holder, event.getSlot());
            case PURCHASE -> handlePurchase(player, gui, holder, event.getSlot());
        };
        if (handled) {
            SoundUtil.play(player, plugin.getShardshopConfig(), "gui-click");
        }
    }

    private boolean handleMain(Player player, ShardshopGuiService gui, int slot) {
        String categoryId = gui.categoryForMainSlot(slot);
        if (categoryId == null) {
            return false;
        }
        if ("cosmetics".equalsIgnoreCase(categoryId) || "cosmetic".equalsIgnoreCase(categoryId)) {
            gui.markNavigating(player);
            gui.openCosmeticHub(player);
            return true;
        }
        if ("chatcolors".equalsIgnoreCase(categoryId) && plugin.getChatColorsGuiService() != null) {
            gui.markNavigating(player);
            plugin.getChatColorsGuiService().openFromShardshop(player);
            return true;
        }
        if ("killeffects".equalsIgnoreCase(categoryId) && plugin.getKillEffectsGuiService() != null) {
            gui.markNavigating(player);
            plugin.getKillEffectsGuiService().openFromShardshop(player);
            return true;
        }
        if ("exclusive".equalsIgnoreCase(categoryId)) {
            gui.markNavigating(player);
            gui.openExclusiveHub(player);
            return true;
        }
        gui.markNavigating(player);
        gui.openCategory(player, categoryId, 1);
        return true;
    }

    private boolean handleCosmeticHub(Player player, ShardshopGuiService gui, int slot) {
        FileConfiguration config = plugin.getShardshopConfig();
        int closeSlot = config.getInt("shop-gui.cosmetic-hub.close-slot", 22);
        if (slot == closeSlot) {
            gui.markNavigating(player);
            gui.openMain(player);
            return true;
        }
        String categoryId = gui.cosmeticHubCategoryForSlot(slot);
        if (categoryId == null) {
            return false;
        }
        if ("chatcolors".equalsIgnoreCase(categoryId) && plugin.getChatColorsGuiService() != null) {
            gui.markNavigating(player);
            plugin.getChatColorsGuiService().openFromShardshop(player);
            return true;
        }
        if ("killeffects".equalsIgnoreCase(categoryId) && plugin.getKillEffectsGuiService() != null) {
            gui.markNavigating(player);
            plugin.getKillEffectsGuiService().openFromShardshop(player);
            return true;
        }
        gui.markNavigating(player);
        gui.openCategory(player, categoryId, 1);
        return true;
    }

    private boolean handleExclusiveHub(Player player, ShardshopGuiService gui, int slot) {
        FileConfiguration config = plugin.getShardshopConfig();
        int closeSlot = config.getInt("shop-gui.exclusive-hub.close-slot", 22);
        if (slot == closeSlot) {
            gui.markNavigating(player);
            gui.openMain(player);
            return true;
        }
        String categoryId = gui.exclusiveHubCategoryForSlot(slot);
        if (categoryId == null) {
            return false;
        }
        gui.markNavigating(player);
        gui.openCategory(player, categoryId, 1);
        return true;
    }

    private boolean handleCategory(Player player, ShardshopGuiService gui, ShardshopHolder holder, int slot) {
        FileConfiguration config = plugin.getShardshopConfig();
        int closeSlot = config.getInt("shop-gui.category.close-slot", 40);
        int prevSlot = config.getInt("shop-gui.category.prev-slot", 36);
        int nextSlot = config.getInt("shop-gui.category.next-slot", 44);

        if (slot == closeSlot) {
            gui.markNavigating(player);
            if (gui.isCosmeticHubCategory(holder.categoryId())) {
                gui.openCosmeticHub(player);
            } else if (gui.isExclusiveHubCategory(holder.categoryId())) {
                gui.openExclusiveHub(player);
            } else {
                gui.openMain(player);
            }
            return true;
        }
        if (slot == prevSlot && holder.page() > 1) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.openCategory(player, holder.categoryId(), holder.page() - 1);
            return true;
        }
        if (slot == nextSlot && holder.page() < gui.catalog().pages(holder.categoryId())) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.openCategory(player, holder.categoryId(), holder.page() + 1);
            return true;
        }

        var itemOpt = gui.catalog().itemAtSlot(holder.categoryId(), holder.page(), slot);
        if (itemOpt.isEmpty()) {
            return false;
        }
        ShardshopItem item = itemOpt.get();
        if (plugin.getShardBalanceService() != null) {
            long balance = plugin.getShardBalanceService().getBalance(player);
            if (balance < item.price()) {
                SoundUtil.play(player, plugin.getShardshopConfig(), "fail");
                MessageUtil.sendFeature(player, plugin.getShardshopConfig(), "shop-insufficient",
                        "{price}", plugin.getShardBalanceService().format(item.price()));
                return true;
            }
        }
        gui.markNavigating(player);
        gui.openPurchase(player, holder.categoryId(), holder.page(), item.id());
        return true;
    }

    private boolean tryQuickBuyCategory(Player player, ShardshopGuiService gui, ShardshopHolder holder,
                                        InventoryClickEvent event) {
        if (plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(player, "shop-quick-buy", false)) {
            return false;
        }
        if (event.getClick() == ClickType.LEFT
                && event.getClickedInventory() == event.getView().getTopInventory()) {
            var itemOpt = gui.catalog().itemAtSlot(holder.categoryId(), holder.page(), event.getSlot());
            if (itemOpt.isPresent()) {
                quickBuy(player, gui, holder, itemOpt.get());
                return true;
            }
        }
        if (event.getClick() == ClickType.NUMBER_KEY) {
            int index = event.getHotbarButton();
            if (index >= 0 && index <= 8) {
                gui.catalog().itemAtQuickBuyIndex(holder.categoryId(), holder.page(), index)
                        .ifPresent(item -> quickBuy(player, gui, holder, item));
            }
            return true;
        }
        if (event.getClick() == ClickType.DROP
                && event.getClickedInventory() == event.getView().getTopInventory()) {
            gui.catalog().itemAtSlot(holder.categoryId(), holder.page(), event.getSlot())
                    .ifPresent(item -> quickBuy(player, gui, holder, item));
            return true;
        }
        return false;
    }

    private void quickBuy(Player player, ShardshopGuiService gui, ShardshopHolder holder, ShardshopItem item) {
        ShardshopHolder purchaseHolder = ShardshopHolder.purchase(holder.categoryId(), holder.page(), item.id());
        completePurchase(player, gui, purchaseHolder, item);
    }

    private void completePurchase(Player player, ShardshopGuiService gui, ShardshopHolder holder, ShardshopItem item) {
        FileConfiguration config = plugin.getShardshopConfig();
        if (plugin.getShardBalanceService() == null) {
            return;
        }
        // Clicking a cosmetic you already own equips it (free) instead of rejecting the
        // purchase — no angry-villager "already own" message, matching /chatcolor's behaviour.
        if (item.type() == ShardshopItem.Type.TAG) {
            PlayerTagService tags = plugin.getPlayerTagService();
            if (tags != null && tags.owns(player.getUniqueId(), item.tagId())) {
                tags.setSelected(player.getUniqueId(), item.tagId());
                SoundUtil.play(player, config, "buy");
                MessageUtil.sendFeature(player, config, "shop-equipped");
                gui.markNavigating(player);
                gui.openCategory(player, holder.categoryId(), holder.page());
                return;
            }
        }

        if (item.type() == ShardshopItem.Type.KILL_EFFECT) {
            var killEffects = plugin.getPlayerKillEffectService();
            if (killEffects != null && killEffects.owns(player.getUniqueId(), item.tagId())) {
                killEffects.setSelected(player.getUniqueId(), item.tagId());
                SoundUtil.play(player, config, "buy");
                MessageUtil.sendFeature(player, config, "shop-equipped");
                gui.markNavigating(player);
                gui.openCategory(player, holder.categoryId(), holder.page());
                return;
            }
        }

        long balance = plugin.getShardBalanceService().getBalance(player);
        if (balance < item.price()) {
            SoundUtil.play(player, config, "fail");
            MessageUtil.sendFeature(player, config, "shop-insufficient",
                    "{price}", plugin.getShardBalanceService().format(item.price()));
            return;
        }

        if (!plugin.getShardBalanceService().removeShards(player.getUniqueId(), item.price())) {
            SoundUtil.play(player, config, "fail");
            MessageUtil.sendFeature(player, config, "shop-insufficient",
                    "{price}", plugin.getShardBalanceService().format(item.price()));
            return;
        }

        deliver(player, item);
        SoundUtil.play(player, config, "buy");
        gui.markNavigating(player);
        gui.openCategory(player, holder.categoryId(), holder.page());
    }

    private boolean handlePurchase(Player player, ShardshopGuiService gui, ShardshopHolder holder, int slot) {
        ShardshopItem item = gui.catalog().item(holder.categoryId(), holder.itemId()).orElse(null);
        if (item == null) {
            return false;
        }
        FileConfiguration config = plugin.getShardshopConfig();
        int cancelSlot = config.getInt("shop-gui.purchase.cancel-slot", 11);
        int confirmSlot = config.getInt("shop-gui.purchase.confirm-slot", 15);

        if (slot == cancelSlot) {
            gui.markNavigating(player);
            gui.openCategory(player, holder.categoryId(), holder.page());
            return true;
        }
        if (slot != confirmSlot) {
            return false;
        }
        completePurchase(player, gui, holder, item);
        return true;
    }

    private void deliver(Player player, ShardshopItem item) {
        if (item.type() == ShardshopItem.Type.TAG) {
            PlayerTagService tags = plugin.getPlayerTagService();
            if (tags != null) {
                tags.grantTag(player.getUniqueId(), item.tagId());
                tags.setSelected(player.getUniqueId(), item.tagId());
            }
            return;
        }
        if (item.type() == ShardshopItem.Type.KILL_EFFECT) {
            var killEffects = plugin.getPlayerKillEffectService();
            if (killEffects != null) {
                killEffects.grantEffect(player.getUniqueId(), item.tagId());
                killEffects.setSelected(player.getUniqueId(), item.tagId());
            }
            return;
        }
        ItemStack stack = new ItemStack(item.material(), item.amount());
        Map<Integer, ItemStack> remains = player.getInventory().addItem(stack);
        for (ItemStack left : remains.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
        for (String command : item.commands()) {
            String parsed = command.replace("{player}", player.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShardshopHolder)) {
            return;
        }
        if (event.getPlayer() instanceof Player player && plugin.getShardshopGuiService() != null) {
            plugin.getShardshopGuiService().consumeNavigating(player);
        }
    }
}
