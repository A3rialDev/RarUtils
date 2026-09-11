package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.chatfilter.ChatHistoryHolder;
import net.rarsmp.rarutils.chatfilter.ChatMonitorHolder;
import net.rarsmp.rarutils.bounty.BountyHolder;
import net.rarsmp.rarutils.coinflip.CoinflipHolder;
import net.rarsmp.rarutils.quests.QuestsHolder;
import net.rarsmp.rarutils.duel.DuelHolder;
import net.rarsmp.rarutils.guard.GuardRegionSettingsHolder;
import net.rarsmp.rarutils.guide.GuideHolder;
import net.rarsmp.rarutils.shop.ShopHolder;
import net.rarsmp.rarutils.stats.LeaderboardHolder;
import net.rarsmp.rarutils.stats.StatsHolder;
import net.rarsmp.rarutils.gui.GuiHolder;
import net.rarsmp.rarutils.settings.AdminSettingsHolder;
import net.rarsmp.rarutils.settings.DevSettingsHolder;
import net.rarsmp.rarutils.settings.SettingsHolder;
import net.rarsmp.rarutils.settings.StaffSettingsHolder;
import net.rarsmp.rarutils.kits.KitEditHolder;
import net.rarsmp.rarutils.kits.KitGuiHolder;
import net.rarsmp.rarutils.kits.KitPreviewHolder;
import net.rarsmp.rarutils.home.HomeHolder;
import net.rarsmp.rarutils.rtp.RtpHolder;
import net.rarsmp.rarutils.shardshop.AfkHolder;
import net.rarsmp.rarutils.spawner.SpawnerHolder;
import net.rarsmp.rarutils.spawn.SpawnHolder;
import net.rarsmp.rarutils.sus.SusHolder;
import net.rarsmp.rarutils.tpa.TpaGuiHolder;
import net.rarsmp.rarutils.warp.WarpHolder;
import net.rarsmp.rarutils.staffhistory.StaffHistoryHolder;
import net.rarsmp.rarutils.invsee.InvSeeHolder;
import net.rarsmp.rarutils.invsee.InvRollbackHolder;
import net.rarsmp.rarutils.invsee.PlayerInventoryLayout;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.EnumMap;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GuiUtil {

    private static final long VIEW_ONLY_MENU_INTERACTION_PAUSE_MS = 500L;
    private static final Map<UUID, Long> viewOnlyMenuInteractionUntil = new ConcurrentHashMap<>();
    private static final EnumMap<Material, ItemStack> FILLER_TEMPLATES = new EnumMap<>(Material.class);

    private GuiUtil() {
    }

    /** Cached glass-pane fillers — clone per slot, skip repeated meta work. */
    public static ItemStack filler(Material material) {
        ItemStack template = FILLER_TEMPLATES.computeIfAbsent(material, GuiUtil::createBlankPane);
        return template.clone();
    }

    public static void fill(Inventory inventory, Material material) {
        ItemStack pane = filler(material);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, pane.clone());
        }
    }

    private static ItemStack createBlankPane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static boolean isPluginGui(InventoryHolder holder) {
        return holder instanceof GuiHolder
                || holder instanceof SettingsHolder
                || holder instanceof AdminSettingsHolder
                || holder instanceof StaffSettingsHolder
                || holder instanceof DevSettingsHolder
                || holder instanceof StaffHistoryHolder
                || holder instanceof InvSeeHolder
                || holder instanceof InvRollbackHolder
                || holder instanceof ChatHistoryHolder
                || holder instanceof ChatMonitorHolder
                || holder instanceof RtpHolder
                || holder instanceof AfkHolder
                || holder instanceof SpawnHolder
                || holder instanceof SusHolder
                || holder instanceof SpawnerHolder
                || holder instanceof WarpHolder
                || holder instanceof HomeHolder
                || holder instanceof TpaGuiHolder
                || holder instanceof ShopHolder
                || holder instanceof GuideHolder
                || holder instanceof GuardRegionSettingsHolder
                || holder instanceof CoinflipHolder
                || holder instanceof QuestsHolder
                || holder instanceof BountyHolder
                || holder instanceof DuelHolder
                || holder instanceof StatsHolder
                || holder instanceof LeaderboardHolder
                || holder instanceof KitGuiHolder
                || holder instanceof KitPreviewHolder
                || holder instanceof KitEditHolder;
    }

    public static boolean hasPluginGuiOpen(Player player) {
        InventoryView view = player.getOpenInventory();
        if (view == null) {
            return false;
        }
        Inventory top = view.getTopInventory();
        return top != null && isPluginGui(top.getHolder());
    }

    /** Menus where the player inventory should behave like vanilla (only the top GUI is locked). */
    public static boolean isViewOnlyMenuGui(InventoryHolder holder) {
        return holder instanceof RtpHolder
                || holder instanceof AfkHolder
                || holder instanceof SpawnHolder
                || holder instanceof WarpHolder
                || holder instanceof GuiHolder
                || holder instanceof HomeHolder
                || holder instanceof TpaGuiHolder
                || holder instanceof SettingsHolder
                || holder instanceof AdminSettingsHolder
                || holder instanceof StaffSettingsHolder
                || holder instanceof DevSettingsHolder
                || holder instanceof StaffHistoryHolder
                || holder instanceof ChatHistoryHolder
                || holder instanceof ChatMonitorHolder
                || holder instanceof InvRollbackHolder
                || holder instanceof ShopHolder
                || holder instanceof GuideHolder
                || holder instanceof StatsHolder
                || holder instanceof LeaderboardHolder
                || holder instanceof BountyHolder;
    }

    public static boolean allowsBottomInventoryInteraction(InventoryHolder holder) {
        return allowsBottomInventoryInteraction(holder, null);
    }

    public static boolean allowsBottomInventoryInteraction(InventoryHolder holder, Player player) {
        if (isViewOnlyMenuGui(holder)) {
            return true;
        }
        if (isSpawnerStorage(holder)) {
            return true;
        }
        if (holder instanceof InvSeeHolder invSee) {
            return player != null && !player.getUniqueId().equals(invSee.targetUuid());
        }
        return false;
    }

  /** @deprecated use {@link #allowsBottomInventoryInteraction(InventoryHolder)} */
    @Deprecated
    public static boolean allowsPlayerInventoryMoves(InventoryHolder holder) {
        return allowsBottomInventoryInteraction(holder);
    }

    /** Fills the entire inventory — call before the real items are placed. */
    public static void fillAll(Inventory inventory, ItemStack filler) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }
    }

    /** Fills every still-empty slot — call after the real items are placed. */
    public static void fillEmpty(Inventory inventory, ItemStack filler) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack current = inventory.getItem(slot);
            if (current == null || current.getType().isAir()) {
                inventory.setItem(slot, filler);
            }
        }
    }

    public static boolean isBlankFiller(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        String typeName = item.getType().name();
        if (!typeName.endsWith("_STAINED_GLASS_PANE") && !typeName.endsWith("_STAINED_GLASS")) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return true;
        }
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(meta.displayName());
        return plain.isBlank();
    }

    public static void applyOutlineFillers(Inventory inventory, ItemStack filler) {
        int size = inventory.getSize();
        if (size % 9 != 0) {
            return;
        }
        int rows = size / 9;
        for (int slot = 0; slot < size; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                inventory.setItem(slot, filler);
            }
        }
    }

    public static boolean hasCursorItem(Player player) {
        ItemStack cursor = player.getItemOnCursor();
        return cursor != null && !cursor.getType().isAir();
    }

    public static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    /** True when the click is on the top inventory and that slot has a real item (not air). */
    public static boolean hasTopInventoryItem(InventoryClickEvent event) {
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return false;
        }
        return !isEmpty(event.getCurrentItem());
    }

    public static void markViewOnlyMenuInteraction(Player player) {
        viewOnlyMenuInteractionUntil.put(
                player.getUniqueId(),
                System.currentTimeMillis() + VIEW_ONLY_MENU_INTERACTION_PAUSE_MS);
    }

    public static void clearViewOnlyMenuInteraction(Player player) {
        viewOnlyMenuInteractionUntil.remove(player.getUniqueId());
    }

    public static boolean canRefreshViewOnlyMenu(Player player) {
        if (hasCursorItem(player)) {
            return false;
        }
        Long until = viewOnlyMenuInteractionUntil.get(player.getUniqueId());
        return until == null || System.currentTimeMillis() >= until;
    }

    public static boolean isSpawnerStorageContentSlot(InventoryHolder holder, int rawSlot) {
        if (!(holder instanceof SpawnerHolder spawnerHolder)
                || spawnerHolder.getType() != SpawnerHolder.GuiType.STORAGE) {
            return false;
        }
        int contentSlots = spawnerHolder.getContentSlots();
        return contentSlots > 0 && rawSlot >= 0 && rawSlot < contentSlots;
    }

    private static boolean isSpawnerStorage(InventoryHolder holder) {
        return holder instanceof SpawnerHolder spawnerHolder
                && spawnerHolder.getType() == SpawnerHolder.GuiType.STORAGE;
    }

    public static boolean shouldBlockInventoryInteraction(InventoryClickEvent event) {
        InventoryView view = event.getView();
        InventoryHolder holder = view.getTopInventory().getHolder();
        if (!isPluginGui(holder)) {
            return false;
        }
        if (isSpawnerStorage(holder)) {
            int topSize = view.getTopInventory().getSize();
            int rawSlot = event.getRawSlot();
            if (isSpawnerStorageContentSlot(holder, rawSlot)) {
                return false;
            }
            if (rawSlot >= topSize) {
                return event.isShiftClick();
            }
            return true;
        }
        if (holder instanceof InvSeeHolder) {
            int topSize = view.getTopInventory().getSize();
            int rawSlot = event.getRawSlot();
            if (rawSlot >= 0 && rawSlot < topSize && !PlayerInventoryLayout.isMappedGuiSlot(rawSlot)) {
                return true;
            }
            return false;
        }
        if (holder instanceof KitEditHolder) {
            int topSize = view.getTopInventory().getSize();
            int rawSlot = event.getRawSlot();
            if (rawSlot >= 0 && rawSlot < topSize) {
                return false;
            }
            return event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                    && event.getClickedInventory() == view.getBottomInventory();
        }
        return shouldBlockDecorativeMenuInteraction(event, view, holder);
    }

  /**
     * Block only the top menu and actions that would pull decorative GUI items into the player inventory.
     * Normal pick up, place, drag, hotbar keys, and offhand swap in the player inventory are allowed.
     */
    private static boolean shouldBlockDecorativeMenuInteraction(InventoryClickEvent event, InventoryView view,
                                                                InventoryHolder holder) {
        int topSize = view.getTopInventory().getSize();
        int rawSlot = event.getRawSlot();

        if (rawSlot >= 0 && rawSlot < topSize) {
            return true;
        }

        if (allowsBottomInventoryInteraction(holder)) {
            return event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                    && event.getClickedInventory() == view.getBottomInventory();
        }

        InventoryAction action = event.getAction();
        if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY
                && event.getClickedInventory() == view.getBottomInventory()) {
            return true;
        }
        if (action == InventoryAction.COLLECT_TO_CURSOR) {
            return true;
        }

        return false;
    }

    public static boolean shouldBlockInventoryDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!isPluginGui(holder)) {
            return false;
        }
        return dragsIntoTopInventory(event);
    }

    public static boolean dragsIntoTopInventory(InventoryDragEvent event) {
        int topSize = event.getView().getTopInventory().getSize();
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                if (isSpawnerStorage(holder) && isSpawnerStorageContentSlot(holder, slot)) {
                    continue;
                }
                if (holder instanceof InvSeeHolder && PlayerInventoryLayout.isMappedGuiSlot(slot)) {
                    continue;
                }
                if (holder instanceof KitEditHolder) {
                    continue;
                }
                return true;
            }
        }
        return false;
    }
}
