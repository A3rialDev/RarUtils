package net.rarsmp.rarutils.shop;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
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

import java.util.List;
import java.util.Map;

public final class ShopGuiListener implements Listener {

    private final RarUtils plugin;

    public ShopGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShopHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);

        if (holder.view() == ShopHolder.View.CATEGORY && tryQuickBuyCategory(player, holder, event)) {
            return;
        }

        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) {
            return;
        }

        SoundUtil.play(player, plugin.getShopConfig(), "ui-click");

        switch (holder.view()) {
            case MAIN -> handleMain(player, event.getSlot());
            case CATEGORY -> handleCategory(player, holder, event.getSlot());
            case PURCHASE -> handlePurchase(player, holder, event.getSlot());
            case STACK_SELECT -> handleStackSelect(player, holder, event.getSlot());
        }
    }

    private void handleMain(Player player, int slot) {
        String categoryId = plugin.getShopGuiService().categoryForMainSlot(slot);
        if (categoryId == null) {
            return;
        }
        plugin.getShopGuiService().markNavigating(player);
        plugin.getShopGuiService().openCategory(player, categoryId, 1);
    }

    private void handleCategory(Player player, ShopHolder holder, int slot) {
        FileConfiguration config = plugin.getShopConfig();
        int closeSlot = config.getInt("gui.category.close-slot", 49);
        int prevSlot = config.getInt("gui.category.prev-slot", 48);
        int nextSlot = config.getInt("gui.category.next-slot", 50);

        if (slot == closeSlot || (holder.page() == 1 && plugin.getShopGuiService().catalog().size(holder.categoryId()) < 54 && slot == 31)) {
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openMain(player);
            return;
        }
        if (slot == prevSlot && holder.page() > 1) {
            SoundUtil.play(player, config, "page-turn");
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openCategory(player, holder.categoryId(), holder.page() - 1);
            return;
        }
        if (slot == nextSlot) {
            int pages = plugin.getShopGuiService().catalog().pages(holder.categoryId());
            if (holder.page() < pages) {
                SoundUtil.play(player, config, "page-turn");
                plugin.getShopGuiService().markNavigating(player);
                plugin.getShopGuiService().openCategory(player, holder.categoryId(), holder.page() + 1);
            }
            return;
        }

        plugin.getShopGuiService().catalog().itemAtSlot(holder.categoryId(), holder.page(), slot).ifPresent(item -> {
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openPurchase(player, holder.categoryId(), holder.page(), item.id(), 1, 1);
        });
    }

    private boolean tryQuickBuyCategory(Player player, ShopHolder holder, InventoryClickEvent event) {
        if (plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(player, "shop-quick-buy", false)) {
            return false;
        }
        if (event.getClick() == ClickType.LEFT
                && event.getClickedInventory() == event.getView().getTopInventory()) {
            var itemOpt = plugin.getShopGuiService().catalog()
                    .itemAtSlot(holder.categoryId(), holder.page(), event.getSlot());
            if (itemOpt.isPresent()) {
                quickBuy(player, holder, itemOpt.get());
                return true;
            }
        }
        if (event.getClick() == ClickType.NUMBER_KEY) {
            int index = event.getHotbarButton();
            if (index >= 0 && index <= 8) {
                plugin.getShopGuiService().catalog()
                        .itemAtQuickBuyIndex(holder.categoryId(), holder.page(), index)
                        .ifPresent(item -> quickBuy(player, holder, item));
            }
            return true;
        }
        if (event.getClick() == ClickType.DROP
                && event.getClickedInventory() == event.getView().getTopInventory()) {
            plugin.getShopGuiService().catalog()
                    .itemAtSlot(holder.categoryId(), holder.page(), event.getSlot())
                    .ifPresent(item -> quickBuy(player, holder, item));
            return true;
        }
        return false;
    }

    private void quickBuy(Player player, ShopHolder holder, ShopItem item) {
        ShopHolder purchaseHolder = new ShopHolder(ShopHolder.View.PURCHASE, holder.categoryId(), holder.page(),
                item.id(), 1, 1);
        completePurchase(player, purchaseHolder, item, true);
    }

    private void handlePurchase(Player player, ShopHolder holder, int slot) {
        ShopItem item = plugin.getShopGuiService().catalog()
                .item(holder.categoryId(), holder.itemId()).orElse(null);
        if (item == null) {
            return;
        }

        FileConfiguration config = plugin.getShopConfig();
        int cancelSlot = config.getInt("gui.purchase.cancel-slot", 21);
        int confirmSlot = config.getInt("gui.purchase.confirm-slot", 23);
        int backSlot = config.getInt("gui.purchase.back-slot", 18);
        int stackSlot = config.getInt("gui.purchase.stack-slot", 22);

        if (slot == backSlot || slot == cancelSlot) {
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openCategory(player, holder.categoryId(), holder.page());
            return;
        }
        if (slot == confirmSlot) {
            completePurchase(player, holder, item);
            return;
        }
        if (slot == stackSlot) {
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openStackSelect(player, holder.categoryId(), holder.page(),
                    holder.itemId(), holder.quantity());
            return;
        }

        int qty = holder.quantity();
        int newQty = qty;

        java.util.List<Integer> minusSlots = config.getIntegerList("gui.purchase.minus-slots");
        java.util.List<Integer> minusAmounts = config.getIntegerList("gui.purchase.minus-amounts");
        java.util.List<Integer> plusSlots = config.getIntegerList("gui.purchase.plus-slots");
        java.util.List<Integer> plusAmounts = config.getIntegerList("gui.purchase.plus-amounts");

        for (int i = 0; i < minusSlots.size() && i < minusAmounts.size(); i++) {
            if (slot == minusSlots.get(i)) {
                newQty = plugin.getShopGuiService().clampQuantity(item, qty - minusAmounts.get(i));
                break;
            }
        }
        for (int i = 0; i < plusSlots.size() && i < plusAmounts.size(); i++) {
            if (slot == plusSlots.get(i)) {
                int add = plusAmounts.get(i);
                if (qty + add > item.maxQuantity() && i == plusAmounts.size() - 1) {
                    newQty = item.maxQuantity();
                } else {
                    newQty = plugin.getShopGuiService().clampQuantity(item, qty + add);
                }
                break;
            }
        }

        if (newQty != qty) {
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openPurchase(player, holder.categoryId(), holder.page(),
                    holder.itemId(), newQty, holder.stackMultiplier());
        }
    }

    private void completePurchase(Player player, ShopHolder holder, ShopItem item) {
        completePurchase(player, holder, item, false);
    }

    private void completePurchase(Player player, ShopHolder holder, ShopItem item, boolean returnToCategory) {
        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return;
        }

        int totalItems = holder.quantity() * holder.stackMultiplier();
        double totalPrice = item.totalPrice(holder.quantity(), holder.stackMultiplier());
        double balance = economy.getBalance(player);

        if (balance < totalPrice) {
            double needed = totalPrice - balance;
            MessageUtil.sendFeature(player, plugin.getShopConfig(), "insufficient",
                    "{needed}", plugin.getShopGuiService().formatMoney(needed));
            SoundUtil.play(player, plugin.getShopConfig(), "fail");
            return;
        }

        if (!economy.removeBalance(player, totalPrice)) {
            SoundUtil.play(player, plugin.getShopConfig(), "fail");
            return;
        }

        ItemStack reward = new ItemStack(item.material(), Math.min(totalItems, item.material().getMaxStackSize()));
        int remaining = totalItems;
        while (remaining > 0) {
            int stackSize = Math.min(remaining, item.material().getMaxStackSize());
            ItemStack stack = new ItemStack(item.material(), stackSize);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack);
            if (!leftover.isEmpty()) {
                leftover.values().forEach(extra ->
                        player.getWorld().dropItemNaturally(player.getLocation(), extra));
            }
            remaining -= stackSize;
        }

        MessageUtil.sendFeature(player, plugin.getShopConfig(), "purchased",
                "{amount}", String.valueOf(totalItems),
                "{item}", stripColor(item.displayName()),
                "{price}", plugin.getShopGuiService().formatMoney(totalPrice));
        SoundUtil.play(player, plugin.getShopConfig(), "buy");

        plugin.getShopGuiService().markNavigating(player);
        if (returnToCategory) {
            plugin.getShopGuiService().openCategory(player, holder.categoryId(), holder.page());
        } else {
            plugin.getShopGuiService().openPurchase(player, holder.categoryId(), holder.page(),
                    holder.itemId(), holder.quantity(), holder.stackMultiplier());
        }
    }

    private void handleStackSelect(Player player, ShopHolder holder, int slot) {
        FileConfiguration config = plugin.getShopConfig();
        if (slot == config.getInt("gui.stack-select.close-slot", 22)) {
            plugin.getShopGuiService().markNavigating(player);
            plugin.getShopGuiService().openPurchase(player, holder.categoryId(), holder.page(),
                    holder.itemId(), holder.quantity(), 1);
            return;
        }

        ShopItem item = plugin.getShopGuiService().catalog()
                .item(holder.categoryId(), holder.itemId()).orElse(null);
        if (item == null) {
            return;
        }

        List<Integer> slots = config.getIntegerList("gui.stack-select.slots");
        if (slots.isEmpty()) {
            slots = List.of(9, 10, 11, 12, 13, 14, 15, 16, 17);
        }
        int stackIndex = slots.indexOf(slot);
        if (stackIndex < 0) {
            return;
        }
        int stacks = stackIndex + 1;
        int stackSize = plugin.getShopGuiService().stackSize(item);
        ShopHolder purchaseHolder = new ShopHolder(ShopHolder.View.PURCHASE, holder.categoryId(), holder.page(),
                holder.itemId(), stackSize, stacks);
        completePurchase(player, purchaseHolder, item);
    }

    private static String stripColor(String input) {
        return input.replaceAll("(?i)(&#[0-9a-f]{6}|&[0-9a-fk-or])", "");
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShopHolder holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (plugin.getShopGuiService().consumeNavigating(player)) {
            return;
        }
        if (holder.view() == ShopHolder.View.CATEGORY
                || holder.view() == ShopHolder.View.PURCHASE
                || holder.view() == ShopHolder.View.STACK_SELECT) {
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getShopGuiService().openMain(player));
        }
    }
}
